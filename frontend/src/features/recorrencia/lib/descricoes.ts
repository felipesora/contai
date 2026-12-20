import type { Frequencia } from '@/features/recorrencia/api/recorrencias';
import { descreverRegra, type Regra } from '@/lib/regraDeData';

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
  return descreverRegra(regra);
}
