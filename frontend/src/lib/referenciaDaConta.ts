import { formatarData } from '@/lib/formatadores';

/** Onde a data do lançamento cai em relação à data de referência do saldo informado (ADR 0022). */
export type PosicaoNaReferencia = 'antes' | 'mesmoDia' | 'depois';

/** Datas ISO ("2026-12-05") se comparam como texto. */
export function posicaoNaReferencia(data: string, dataReferencia: string): PosicaoNaReferencia {
  if (data < dataReferencia) return 'antes';
  if (data === dataReferencia) return 'mesmoDia';
  return 'depois';
}

export const AVISO_LANCAMENTO_ANTERIOR =
  'Esse lançamento é de antes do saldo que você informou, então não muda o saldo atual. Ele só entra no histórico do mês.';

/** Com a data, e não "hoje": a edição pode acontecer dias depois de o saldo ser informado. */
export function perguntaMesmoDia(dataReferencia: string): string {
  return `Esse valor já estava no saldo que você informou em ${formatarData(dataReferencia)}?`;
}

/** Na transferência são duas contas, cada uma com o seu saldo informado: a pergunta diz de qual se trata. */
export function perguntaDaTransferencia(
  conta: { nome: string; dataReferencia: string },
  ponta: 'origem' | 'destino',
): string {
  const oQueHouve = ponta === 'origem' ? 'saído' : 'entrado';
  const doSaldo = ponta === 'origem' ? 'do saldo' : 'no saldo';
  return `Esse valor já tinha ${oQueHouve} ${doSaldo} de ${conta.nome} que você informou em ${formatarData(conta.dataReferencia)}?`;
}
