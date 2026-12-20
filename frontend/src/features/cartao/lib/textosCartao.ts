import type { FaturaResumida } from '@/api/cartoes';
import type { FaturaEmAberto } from '@/features/cartao/api/cartoes';
import { ehNegativo, negar, type ValorApi } from '@/lib/dinheiro';
import { formatarData, formatarMoeda } from '@/lib/formatadores';
import { fraseDoAjuste, type TipoRegra } from '@/lib/regraDeData';

/** O que a pessoa deve vem negativo da API e aparece positivo; o crédito aparece dito. */
export function textoDoTotal(total: ValorApi): string {
  if (ehNegativo(total) || total === '0.00') return formatarMoeda(negar(total));
  return `${formatarMoeda(total)} a seu favor`;
}

export function textoDoLimite(disponivel: ValorApi, limite: ValorApi): string {
  if (ehNegativo(disponivel)) {
    return `Passou do limite de ${formatarMoeda(limite)} em ${formatarMoeda(negar(disponivel))}`;
  }
  return `Disponível: ${formatarMoeda(disponivel)} de ${formatarMoeda(limite)}`;
}

/** Pela situação que veio da API, sem comparar datas no navegador. */
export function textoDoVencimento({
  situacao,
  vencimento,
}: Pick<FaturaResumida, 'situacao' | 'vencimento'>): string {
  return `${situacao === 'ATRASADA' ? 'Venceu' : 'Vence'} em ${formatarData(vencimento)}`;
}

export function textoDaFaturaAtual(
  fatura: Pick<FaturaEmAberto, 'fechamento' | 'vencimento'>,
): string {
  return `A fatura atual fecha em ${formatarData(fatura.fechamento)} e vence em ${formatarData(fatura.vencimento)}.`;
}

/** Dia fixo e dia útil são fáceis de confundir: diz o que cada um quer dizer. */
export function explicarRegra(tipo: TipoRegra): string {
  const ajuste = fraseDoAjuste('DESPESA', tipo);
  if (tipo === 'DIA_UTIL') return `Conta só os dias úteis, desde o começo do mês. ${ajuste}`;
  if (tipo === 'DIA_FIXO') return `O mesmo dia todo mês. ${ajuste}`;
  return ajuste;
}
