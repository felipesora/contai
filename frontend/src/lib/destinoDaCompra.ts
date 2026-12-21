import type { FaturaDaCompra, ResumoDaFatura } from '@/api/cartoes';
import { formatarData } from '@/lib/formatadores';
import { formatarMes } from '@/lib/mes';

/** Pela situação que veio da API, sem comparar datas no navegador. */
export function venceEm({ situacao, vencimento }: Pick<ResumoDaFatura, 'situacao' | 'vencimento'>) {
  const venceu = situacao === 'ATRASADA' || situacao === 'PAGA';
  return `${venceu ? 'venceu' : 'vence'} em ${formatarData(vencimento)}`;
}

/**
 * "Vai para a fatura de janeiro de 2027, que fecha em 05/01/2027 e vence em 11/01/2027." O fechamento explica por que
 * uma compra de depois dele cai na fatura seguinte.
 */
export function textoDoDestino(fatura: ResumoDaFatura, parcelas = 1): string {
  const oQue = parcelas > 1 ? 'A primeira parcela vai' : 'Vai';
  const fechou = ['FECHADA', 'ATRASADA', 'PAGA'].includes(fatura.situacao);
  return `${oQue} para a fatura de ${formatarMes(fatura.mesReferencia)}, que ${fechou ? 'fechou' : 'fecha'} em ${formatarData(fatura.fechamento)} e ${venceEm(fatura)}.`;
}

/** Falso se a fatura da data já foi paga ou é de antes da primeira do cartão: a API recusa a compra nela. */
export function recebeCompras({ sugerida, opcoes }: FaturaDaCompra): boolean {
  return opcoes.some((o) => o.mesReferencia === sugerida.mesReferencia);
}

export function textoQueNaoRecebe(sugerida: ResumoDaFatura): string {
  return `Pela data, seria a fatura de ${formatarMes(sugerida.mesReferencia)}, que não recebe mais compras.`;
}
