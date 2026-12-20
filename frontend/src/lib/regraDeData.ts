/** Em que dia algo cai no mês (ADR 0025). A data de cada mês depende dos feriados e vem sempre do backend. */
export const TIPOS_REGRA = ['DIA_FIXO', 'DIA_UTIL', 'ULTIMO_DIA'] as const;

export type TipoRegra = (typeof TIPOS_REGRA)[number];

/** Como a API manda e recebe; o número é null no último dia do mês. */
export type Regra = { tipo: TipoRegra; numero: number | null };

// Mesmos limites da RegraDeData do backend
export const MAIOR_DIA_FIXO = 31;
export const MAIOR_DIA_UTIL = 15;

export const numeroEntre = (texto: string, maior: number) =>
  /^\d{1,2}$/.test(texto) && Number(texto) >= 1 && Number(texto) <= maior;

/** O que falta no número digitado, ou null se ele serve para o tipo de regra. */
export function erroDoNumero(tipo: TipoRegra, numero: string): string | null {
  if (tipo === 'DIA_FIXO' && !numeroEntre(numero, MAIOR_DIA_FIXO)) {
    return `Informe um dia de 1 a ${MAIOR_DIA_FIXO}.`;
  }
  if (tipo === 'DIA_UTIL' && !numeroEntre(numero, MAIOR_DIA_UTIL)) {
    return `Informe um dia útil de 1 a ${MAIOR_DIA_UTIL}.`;
  }
  return null;
}

/** Os rádios e campos devolvem texto: o número vira número só no envio. */
export function regraDoFormulario(tipo: TipoRegra, numero: string): Regra {
  return { tipo, numero: tipo === 'ULTIMO_DIA' ? null : Number(numero) };
}

/** "todo dia 10", "5º dia útil", "último dia do mês". */
export function descreverRegra({ tipo, numero }: Regra): string {
  if (tipo === 'DIA_FIXO') return `todo dia ${numero}`;
  if (tipo === 'DIA_UTIL') return `${numero}º dia útil`;
  return 'último dia do mês';
}

/**
 * O que acontece quando a data cai em dia sem banco, ou o que conta como dia útil. A receita antecipa e conta o
 * sábado; a despesa adia e não conta.
 */
export function fraseDoAjuste(tipo: 'RECEITA' | 'DESPESA', tipoRegra: TipoRegra): string {
  if (tipoRegra === 'DIA_UTIL') {
    return tipo === 'RECEITA' ? 'Sábado conta como dia útil.' : 'Sábado não conta como dia útil.';
  }
  return tipo === 'RECEITA'
    ? 'Se cair em dia sem banco, antecipa.'
    : 'Se cair em dia sem banco, passa para o próximo dia útil.';
}
