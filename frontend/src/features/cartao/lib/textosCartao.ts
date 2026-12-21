import type { FaturaResumida } from '@/api/cartoes';
import type { FaturaEmAberto } from '@/features/cartao/api/cartoes';
import { ehNegativo, negar, type ValorApi } from '@/lib/dinheiro';
import { formatarData, formatarMoeda } from '@/lib/formatadores';
import { formatarMes } from '@/lib/mes';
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

export type RegraEscolhida = { tipo: TipoRegra; numero: string };

/** "dia 10", "4º dia útil" ou "último dia do mês": o modo vai escrito, para um modo errado saltar aos olhos. */
export function descreverRegra({ tipo, numero }: RegraEscolhida): string {
  if (tipo === 'ULTIMO_DIA') return 'último dia do mês';
  const n = Number(numero.trim());
  return tipo === 'DIA_UTIL' ? `${n}º dia útil` : `dia ${n}`;
}

/**
 * "Na fatura de janeiro de 2027: fecha em 07/01/2027 (4º dia útil) e vence em 15/01/2027 (10º dia útil)." As datas
 * vêm do backend; o modo, do formulário.
 */
export function previaDaFatura(
  fatura: Pick<FaturaEmAberto, 'mesReferencia' | 'fechamento' | 'vencimento'>,
  fechamento: RegraEscolhida,
  vencimento: RegraEscolhida,
): string {
  return `Na fatura de ${formatarMes(fatura.mesReferencia)}: fecha em ${formatarData(fatura.fechamento)} (${descreverRegra(fechamento)}) e vence em ${formatarData(fatura.vencimento)} (${descreverRegra(vencimento)}).`;
}

/** Uma linha por campo, só o que o modo quer dizer; o ajuste de fim de semana vai uma vez, na prévia. */
export function explicarRegra(tipo: TipoRegra): string {
  if (tipo === 'DIA_UTIL') return 'Conta só os dias úteis do mês.';
  if (tipo === 'DIA_FIXO') return 'O mesmo dia todo mês.';
  return 'O último dia de cada mês.';
}

export const AJUSTE_DO_CARTAO = fraseDoAjuste('DESPESA', 'DIA_FIXO');
