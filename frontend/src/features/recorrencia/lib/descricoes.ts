import type { Frequencia, Regra, TipoMovimento } from '@/features/recorrencia/api/recorrencias';

export const NOMES_DOS_MESES = [
  'janeiro',
  'fevereiro',
  'março',
  'abril',
  'maio',
  'junho',
  'julho',
  'agosto',
  'setembro',
  'outubro',
  'novembro',
  'dezembro',
] as const;

/** 1 → "janeiro". */
export function nomeDoMes(mesDoAno: number): string {
  return NOMES_DOS_MESES[mesDoAno - 1];
}

/**
 * Em que dia a recorrência cai, em palavras: "todo dia 10", "5º dia útil", "todo ano, 15 de janeiro".
 * Descreve só a regra: a data de cada mês depende dos feriados e é calculada no backend (ADR 0025).
 */
export function descreverQuando({
  frequencia,
  mesDoAno,
  regra,
}: {
  frequencia: Frequencia;
  mesDoAno: number | null;
  regra: Regra;
}): string {
  if (frequencia === 'ANUAL' && mesDoAno) {
    const mes = nomeDoMes(mesDoAno);
    if (regra.tipo === 'DIA_FIXO') return `todo ano, ${regra.numero} de ${mes}`;
    if (regra.tipo === 'DIA_UTIL') return `todo ano, ${regra.numero}º dia útil de ${mes}`;
    return `todo ano, último dia de ${mes}`;
  }
  if (regra.tipo === 'DIA_FIXO') return `todo dia ${regra.numero}`;
  if (regra.tipo === 'DIA_UTIL') return `${regra.numero}º dia útil`;
  return 'último dia do mês';
}

/**
 * O que acontece quando a data cai em dia sem banco, ou o que conta como dia útil (ADR 0025). A receita
 * antecipa e conta o sábado; a despesa adia e não conta.
 */
export function fraseDoAjuste(tipo: TipoMovimento, tipoRegra: Regra['tipo']): string {
  if (tipoRegra === 'DIA_UTIL') {
    return tipo === 'RECEITA' ? 'Sábado conta como dia útil.' : 'Sábado não conta como dia útil.';
  }
  return tipo === 'RECEITA'
    ? 'Se cair em dia sem banco, antecipa.'
    : 'Se cair em dia sem banco, passa para o próximo dia útil.';
}
