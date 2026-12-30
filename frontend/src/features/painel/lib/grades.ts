/*
 * As colunas do painel. Ficam aqui porque o conteúdo e o skeleton usam as mesmas: se fossem diferentes, a tela pularia
 * ao terminar de carregar.
 */

/**
 * Três colunas só no `xl`: antes, os números quebrariam. Sem o previsto (mês passado), duas, para não sobrar um buraco no
 * lugar dele.
 */
export function gradeDosSaldos(comPrevisto: boolean): string {
  return comPrevisto
    ? 'grid gap-5 sm:grid-cols-2 xl:grid-cols-[minmax(0,1.5fr)_minmax(0,1.25fr)_minmax(0,1fr)]'
    : 'grid gap-5 sm:grid-cols-[minmax(0,1.5fr)_minmax(0,1fr)]';
}

/** Lado a lado só no `xl`: antes, com o menu aberto, "Confirmar na fatura" espremeria o nome do vencimento. */
export const GRADE_DOS_BLOCOS =
  'grid grid-cols-[minmax(0,1fr)] gap-5 xl:grid-cols-[minmax(0,1.35fr)_minmax(0,1fr)]';

export const GRADE_DOS_GRAFICOS =
  'grid grid-cols-[minmax(0,1fr)] gap-5 xl:grid-cols-[minmax(0,1fr)_minmax(0,1.9fr)]';

export const GRADE_DA_COMPRA =
  'grid grid-cols-[minmax(0,1fr)] items-start gap-5 xl:grid-cols-[minmax(0,1.15fr)_minmax(0,1fr)]';
