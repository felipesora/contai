import type {
  InvestimentoDetalhado,
  ItemDoHistorico,
} from '@/features/investimento/api/investimentos';
import { ehNegativo, negar, somar, type ValorApi } from '@/lib/dinheiro';

/**
 * O que a tela mostra enquanto a pessoa digita. Repete as contas da ADR 0030 só para ajudar: quem decide é a API. Null
 * quando a API recusaria, porque aí a mensagem dela explica melhor.
 */

/** O histórico traz o valor sempre positivo: o tipo diz se ele entrou ou saiu. */
export const comSinal = ({ tipo, valor }: Pick<ItemDoHistorico, 'tipo' | 'valor'>): ValorApi =>
  tipo === 'RESGATE' || tipo === 'DESPESA' ? negar(valor) : valor;

/** Quanto o produto valia no fim do dia, sem o que entrou e saiu depois. Só do último valor informado em diante. */
function valorNoDia({ valorAtual, historico }: InvestimentoDetalhado, data: string): ValorApi {
  const depois = historico.filter((item) => item.tipo !== 'VALOR' && item.data > data);
  return somar([valorAtual, ...depois.map((item) => negar(comSinal(item)))]);
}

const temValorMaisNovo = ({ atualizadoEm }: InvestimentoDetalhado, data: string) =>
  atualizadoEm !== null && atualizadoEm > data;

/** Quanto mudou em relação ao que o ContAI tinha naquele dia, ou `soHistorico` se já há um valor mais novo. */
export function previaDoValor(
  produto: InvestimentoDetalhado,
  valor: ValorApi,
  data: string,
): { soHistorico: true } | { soHistorico: false; variacao: ValorApi } {
  if (temValorMaisNovo(produto, data)) return { soHistorico: true };
  return { soHistorico: false, variacao: somar([valor, negar(valorNoDia(produto, data))]) };
}

export type PreviaDoResgate =
  | { tipo: 'total'; rendimentoFinal: ValorApi }
  | { tipo: 'parcial'; passaAValer: ValorApi }
  | { tipo: 'valorNaoMuda' };

export function previaDoResgate(
  produto: InvestimentoDetalhado,
  { valor, data, total }: { valor: ValorApi; data: string; total: boolean },
): PreviaDoResgate | null {
  if (total) {
    if (produto.historico.some((item) => item.data > data)) return null;
    // O valor atual vai a zero, e sobra resgatado - aplicado
    const rendimentoFinal = somar([produto.resgatado, valor, negar(produto.aplicado)]);
    return { tipo: 'total', rendimentoFinal };
  }
  if (temValorMaisNovo(produto, data)) return { tipo: 'valorNaoMuda' };
  const passaAValer = somar([produto.valorAtual, negar(valor)]);
  return ehNegativo(passaAValer) ? null : { tipo: 'parcial', passaAValer };
}
