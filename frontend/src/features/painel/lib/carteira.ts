import type { Saldos, Vencimento } from '@/features/painel/api/painel';
import {
  chaveDoVencimento,
  textoDoAviso,
  textoDoBotao,
  ultimoDiaDoMes,
} from '@/features/painel/lib/vencimentos';
import { diasEntre, mesDaData } from '@/lib/datas';
import { ehNegativo, negar, somar } from '@/lib/dinheiro';
import { formatarDiaDaSemana, formatarDiaEMes, formatarMoeda } from '@/lib/formatadores';
import { nomeDoMesDe } from '@/lib/mes';

/** Quantos dias antes de vencer a conta vira aviso. O próprio dia conta. */
export const DIAS_DE_AVISO = 3;

/** Da mais urgente para a menos. */
export const SITUACOES_DA_CARTEIRA = [
  'PAGA',
  'ATRASADA',
  'VENCENDO',
  'FALTANDO',
  'BOAS_VINDAS',
  'EM_DIA',
] as const;
export type SituacaoDaCarteira = (typeof SITUACOES_DA_CARTEIRA)[number];

export type AparenciaDaCarteira = 'cheia' | 'paga' | 'conta' | 'vazia';

export type DadosDaCarteira = {
  /** Na ordem da API: por data, com os atrasados primeiro. */
  vencimentos: Vencimento[];
  /** O do mês atual. */
  previsto: Saldos['previsto'];
  /** O dia do backend: `hojeEmSaoPaulo()`. */
  hoje: string;
  nome: string;
  primeiraVez: boolean;
  /** A conta que a pessoa acabou de pagar no painel. */
  recemPago: Vencimento | null;
  valoresOcultos: boolean;
};

export type ConteudoDaCarteira = {
  situacao: SituacaoDaCarteira;
  aparencia: AparenciaDaCarteira;
  texto: string;
  /** O que o botão paga. Null quando não há botão. */
  vencimentoDoBotao: Vencimento | null;
};

const APARENCIAS: Record<SituacaoDaCarteira, AparenciaDaCarteira> = {
  PAGA: 'paga',
  ATRASADA: 'conta',
  VENCENDO: 'conta',
  FALTANDO: 'vazia',
  BOAS_VINDAS: 'cheia',
  EM_DIA: 'cheia',
};

export function ehMaisUrgente(situacao: SituacaoDaCarteira, que: SituacaoDaCarteira): boolean {
  return SITUACOES_DA_CARTEIRA.indexOf(situacao) < SITUACOES_DA_CARTEIRA.indexOf(que);
}

export function conteudoDaCarteira(dados: DadosDaCarteira): ConteudoDaCarteira {
  const { situacao, texto, vencimentoDoBotao = null } = escolher(dados);
  return { situacao, aparencia: APARENCIAS[situacao], texto, vencimentoDoBotao };
}

type Escolha = {
  situacao: SituacaoDaCarteira;
  texto: string;
  vencimentoDoBotao?: Vencimento | null;
};

/** A ordem dos `if` é a da urgência: vale a primeira situação verdadeira. */
function escolher({
  vencimentos,
  previsto,
  hoje,
  nome,
  primeiraVez,
  recemPago,
  valoresOcultos,
}: DadosDaCarteira): Escolha {
  const contas = vencimentos.filter(ehContaAPagar);
  const mes = mesDaData(hoje);
  const nomeDoMes = nomeDoMesDe(mes);
  const fimDoMes = ultimoDiaDoMes(mes);
  const contasNoMes = contas.filter((conta) => conta.data <= fimDoMes);

  if (recemPago) {
    // Enquanto a lista recarrega, a conta paga ainda pode estar nela
    const chave = chaveDoVencimento(recemPago);
    const restantes = contasNoMes.filter((conta) => chaveDoVencimento(conta) !== chave).length;
    const resto =
      restantes === 0
        ? `Nenhuma conta a pagar até o fim de ${nomeDoMes}.`
        : `${faltamContas(restantes)} em ${nomeDoMes}.`;
    return { situacao: 'PAGA', texto: `${textoDoAviso(recemPago)} ${resto}` };
  }

  const atrasadas = contas.filter((conta) => conta.atrasado);
  if (atrasadas.length > 0) {
    return { situacao: 'ATRASADA', ...avisoDeAtrasadas(atrasadas) };
  }

  const vencendo = contas.filter((conta) => diasEntre(hoje, conta.data) <= DIAS_DE_AVISO);
  if (vencendo.length > 0) {
    return { situacao: 'VENCENDO', ...avisoDeVencendo(vencendo, hoje) };
  }

  const diaPar = new Date(hoje).getUTCDate() % 2 === 0;

  // Com os valores ocultos, só dizer que vai faltar já contaria o que a pessoa escondeu
  if (previsto && ehNegativo(previsto.saldo) && !valoresOcultos) {
    const falta = formatarMoeda(negar(previsto.saldo));
    return {
      situacao: 'FALTANDO',
      texto: diaPar
        ? `Com o que está previsto, vão faltar ${falta} até ${formatarDiaEMes(fimDoMes)}.`
        : `O saldo não cobre ${nomeDoMes}: faltam ${falta}.`,
    };
  }

  if (primeiraVez) {
    const resumo =
      contasNoMes.length === 0
        ? `Nenhuma conta para pagar em ${nomeDoMes}.`
        : `${faltamContas(contasNoMes.length)} para fechar ${nomeDoMes}.`;
    return { situacao: 'BOAS_VINDAS', texto: `Olá, ${primeiroNome(nome)}. ${resumo}` };
  }

  if (contas.length === 0) {
    return { situacao: 'EM_DIA', texto: 'Nenhuma conta para pagar nos próximos 30 dias.' };
  }
  const proxima = formatarDiaEMes(contas[0].data);
  return {
    situacao: 'EM_DIA',
    texto: diaPar
      ? `Próxima conta em ${proxima}. Nada vence até lá.`
      : `Contas em dia. A próxima vence em ${proxima}.`,
  };
}

/** A recorrência no cartão fica de fora: o dinheiro dela sai na fatura, e contar as duas somaria em dobro (ADR 0027). */
export function ehContaAPagar({ movimento, tipo, cartao }: Vencimento): boolean {
  return movimento === 'DESPESA' && (tipo === 'FATURA' || cartao === null);
}

function avisoDeAtrasadas(contas: Vencimento[]): Omit<Escolha, 'situacao'> {
  if (contas.length > 1) {
    return { texto: `${contas.length} contas atrasadas: ${totalDe(contas)} no total.` };
  }
  const [conta] = contas;
  return comPergunta(
    conta,
    `${conta.nome} venceu em ${formatarDiaEMes(conta.data)}, ${totalDe(contas)}.`,
  );
}

function avisoDeVencendo(contas: Vencimento[], hoje: string): Omit<Escolha, 'situacao'> {
  if (contas.length > 1) {
    const ultima = contas[contas.length - 1].data;
    const ate = ultima === hoje ? 'hoje' : `até ${diaDaFrase(ultima, hoje)}`;
    return { texto: `${contas.length} contas vencem ${ate}: ${totalDe(contas)} no total.` };
  }
  const [conta] = contas;
  return comPergunta(
    conta,
    `${conta.nome} vence ${diaDaFrase(conta.data, hoje)}, ${totalDe(contas)}.`,
  );
}

/** A fatura que ainda não fechou não pode ser paga: sem botão e sem pergunta. */
function comPergunta(conta: Vencimento, frase: string): Omit<Escolha, 'situacao'> {
  if (textoDoBotao(conta) === null) return { texto: frase };
  return { texto: `${frase} Já foi paga?`, vencimentoDoBotao: conta };
}

/** Os vencimentos vêm negativos, e a frase mostra quanto pagar. */
function totalDe(contas: Vencimento[]): string {
  return formatarMoeda(negar(somar(contas.map((conta) => conta.valor))));
}

function diaDaFrase(data: string, hoje: string): string {
  const dias = diasEntre(hoje, data);
  if (dias === 0) return 'hoje';
  if (dias === 1) return 'amanhã';
  return formatarDiaDaSemana(data);
}

function faltamContas(quantas: number): string {
  return quantas === 1 ? 'Falta 1 conta' : `Faltam ${quantas} contas`;
}

function primeiroNome(nome: string): string {
  return nome.trim().split(/\s+/)[0];
}
