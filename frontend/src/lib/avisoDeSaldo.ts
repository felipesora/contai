import type { Cartao } from '@/api/cartoes';
import type { Conta } from '@/api/contas';
import { ehNegativo, negar, paraCentavos, somar, type ValorApi } from '@/lib/dinheiro';
import { formatarMoeda } from '@/lib/formatadores';
import { posicaoNaReferencia } from '@/lib/referenciaDaConta';
import { valoresOcultos } from '@/lib/valoresOcultos';

/**
 * Avisos de que o valor passa do saldo ou do limite. Nunca bloqueiam: cheque especial existe, e a compra pode já ter
 * acontecido. Com os valores ocultos, saem sem nenhum número.
 */

const NADA: ValorApi = '0.00';

/** Uma saída de dinheiro da conta, digitada ou já gravada. */
export type Saida = {
  /** Positivo. Null enquanto o que foi digitado não é um valor. */
  valor: ValorApi | null;
  data: string;
  /** A resposta de "já estava no saldo?", que só vale no dia da referência (ADR 0022). */
  jaEstavaNoSaldo: boolean;
};

/** Quanto a saída tira do saldo atual: nada, se ela já está no saldo que a pessoa informou. */
function quantoTira({ valor, data, jaEstavaNoSaldo }: Saida, dataReferencia: string): ValorApi {
  const posicao = posicaoNaReferencia(data, dataReferencia);
  const jaContada = posicao === 'antes' || (posicao === 'mesmoDia' && jaEstavaNoSaldo);
  return valor === null || jaContada ? NADA : valor;
}

/**
 * Quanto sobra depois da troca, se ficar negativo e pior do que está; senão, null. O disponível já conta o valor
 * antigo, então ele volta antes de o novo sair.
 */
function faltaDepois(disponivel: ValorApi, novo: ValorApi, antigo: ValorApi): ValorApi | null {
  const depois = somar([disponivel, antigo, negar(novo)]);
  return ehNegativo(depois) && paraCentavos(novo) > paraCentavos(antigo) ? depois : null;
}

/** `gravada` é a saída como estava antes da edição. */
export function avisoDeSaldo(
  conta: Pick<Conta, 'nome' | 'saldoAtual' | 'dataReferencia'>,
  nova: Saida,
  gravada?: Saida,
): string | null {
  if (nova.valor === null || !nova.data) return null;
  const depois = faltaDepois(
    conta.saldoAtual,
    quantoTira(nova, conta.dataReferencia),
    gravada ? quantoTira(gravada, conta.dataReferencia) : NADA,
  );
  if (depois === null) return null;
  if (valoresOcultos()) return `Esse valor passa do saldo da conta ${conta.nome}.`;
  return gravada
    ? `Com essa mudança, a conta ${conta.nome} fica com ${formatarMoeda(depois)}.`
    : `A conta ${conta.nome} tem ${formatarMoeda(conta.saldoAtual)}. Depois disso, ela fica com ${formatarMoeda(depois)}.`;
}

/** Compara o valor total, e não o da parcela: as parcelas futuras também ocupam o limite. Os valores são positivos. */
export function avisoDeLimite(
  limiteDisponivel: Cartao['limiteDisponivel'],
  novo: ValorApi | null,
  gravado?: ValorApi,
): string | null {
  if (limiteDisponivel === null || novo === null) return null;
  const depois = faltaDepois(limiteDisponivel, novo, gravado ?? NADA);
  if (depois === null) return null;
  const inicio = gravado ? 'Com essa mudança, a compra passa' : 'Essa compra passa';
  return valoresOcultos()
    ? `${inicio} do limite disponível.`
    : `${inicio} do limite disponível em ${formatarMoeda(negar(depois))}.`;
}
