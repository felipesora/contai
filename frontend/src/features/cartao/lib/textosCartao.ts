import type { FaturaResumida } from '@/api/cartoes';
import type { FaturaPrevista } from '@/api/faturasPrevistas';
import type { FaturaEmAberto } from '@/features/cartao/api/cartoes';
import { ehNegativo, negar, type ValorApi } from '@/lib/dinheiro';
import { formatarData, formatarMoeda } from '@/lib/formatadores';
import { formatarMes } from '@/lib/mes';
import { fraseDoAjuste, type TipoRegra } from '@/lib/regraDeData';
import { valoresOcultos } from '@/lib/valoresOcultos';

/** O que a pessoa deve vem negativo da API e aparece positivo; o crédito aparece dito, a não ser com os valores ocultos. */
export function textoDoTotal(total: ValorApi): string {
  if (valoresOcultos()) return formatarMoeda(total);
  if (ehNegativo(total) || total === '0.00') return formatarMoeda(negar(total));
  return `${formatarMoeda(total)} a seu favor`;
}

/** "Inclui R$ 110,00 de 2 recorrências ainda não confirmadas." */
export function textoDasRecorrencias({
  totalDasRecorrencias,
  quantidadeDeRecorrencias: quantidade,
}: Pick<FaturaPrevista, 'totalDasRecorrencias' | 'quantidadeDeRecorrencias'>): string {
  const recorrencias =
    quantidade === 1
      ? '1 recorrência ainda não confirmada'
      : `${quantidade} recorrências ainda não confirmadas`;
  return `Inclui ${formatarMoeda(negar(totalDasRecorrencias))} de ${recorrencias}.`;
}

export function textoDoLimite(disponivel: ValorApi, limite: ValorApi): string {
  if (ehNegativo(disponivel) && !valoresOcultos()) {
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

/** Para o desenho do cartão, onde o texto precisa ser curto: "dia 10", "4º dia útil", "último dia". */
export function regraNoCartao(tipo: TipoRegra, numero: string | number | null): string {
  if (tipo === 'ULTIMO_DIA') return 'último dia';
  if (!numero) return '––';
  return tipo === 'DIA_UTIL' ? `${numero}º dia útil` : `dia ${numero}`;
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

/** Uma frase só para as duas datas: fechamento e vencimento são os dois por dia útil, ou nenhum é (ADR 0027). */
export function ajusteDoCartao(fechamento: TipoRegra): string {
  return fraseDoAjuste('DESPESA', fechamento);
}
