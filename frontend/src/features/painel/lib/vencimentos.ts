import type { PrevistoAConfirmar } from '@/api/previstos';
import type { Vencimento } from '@/features/painel/api/painel';
import { textoConfirmar } from '@/lib/confirmarPrevisto';
import { hojeIso } from '@/lib/datas';
import type { Mes } from '@/lib/mes';

/** Sem ação, sem botão: a fatura que ainda não fechou não pode ser paga. */
export function textoDoBotao(vencimento: Vencimento): string | null {
  if (vencimento.acao === 'PAGAR') return 'Pagar fatura';
  if (vencimento.acao === 'CONFIRMAR') {
    return textoConfirmar({ tipo: vencimento.movimento, cartao: vencimento.cartao });
  }
  return null;
}

/** Na fatura, o cartão; na recorrência, a conta ou o cartão dela. */
export function ondeCai(vencimento: Vencimento): string | undefined {
  if (vencimento.tipo === 'FATURA') return vencimento.cartao?.nome;
  return (vencimento.conta ?? vencimento.cartao)?.nome;
}

export function chaveDoVencimento(vencimento: Vencimento): string {
  const alvo = vencimento.recorrenciaId ?? vencimento.cartao?.id;
  return `${vencimento.tipo}-${alvo}-${vencimento.mesReferencia}`;
}

/** A fatura do vencimento, na tela do cartão. */
export function linkDaFatura(vencimento: Vencimento): string | null {
  if (vencimento.tipo !== 'FATURA' || !vencimento.cartao) return null;
  return `/cartoes/${vencimento.cartao.id}?fatura=${vencimento.mesReferencia}`;
}

/** No formato dos diálogos de confirmar. O vencimento não diz se o cartão está arquivado: a API recusa, se estiver. */
export function previstoDoVencimento(
  vencimento: Vencimento & { recorrenciaId: string },
): PrevistoAConfirmar {
  return {
    recorrenciaId: vencimento.recorrenciaId,
    mesReferencia: vencimento.mesReferencia,
    nome: vencimento.nome,
    tipo: vencimento.movimento,
    valor: vencimento.valor,
    conta: vencimento.conta,
    cartao: vencimento.cartao && { ...vencimento.cartao, arquivado: false },
  };
}

/** A data do vencimento ou, se ela ainda não chegou, hoje: o lançamento não pode ter data futura. */
export function dataSugerida(vencimento: Pick<Vencimento, 'data'>, hoje = hojeIso()): string {
  return vencimento.data > hoje ? hoje : vencimento.data;
}

/** "2027-01" → "2027-01-31": a data do saldo previsto. */
export function ultimoDiaDoMes(mes: Mes): string {
  const [ano, m] = mes.split('-').map(Number);
  const dia = new Date(Date.UTC(ano, m, 0)).getUTCDate();
  return `${mes}-${String(dia).padStart(2, '0')}`;
}
