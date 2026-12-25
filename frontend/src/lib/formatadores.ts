import { valoresOcultos } from '@/lib/valoresOcultos';

const moeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

const moedaCurta = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
  notation: 'compact',
  maximumFractionDigits: 1,
});

export const MOEDA_OCULTA = 'R$ ••••';

// timeZone UTC: sem isso, "2026-12-01" vira 30/11 no fuso do Brasil (-3h).
const data = new Intl.DateTimeFormat('pt-BR', { timeZone: 'UTC' });
const diaEMes = new Intl.DateTimeFormat('pt-BR', {
  day: '2-digit',
  month: '2-digit',
  timeZone: 'UTC',
});
const diaDaSemana = new Intl.DateTimeFormat('pt-BR', { weekday: 'long', timeZone: 'UTC' });

/**
 * Aceita a string decimal da API ("4100.00") e formata direto, sem passar por `number`: o
 * Intl.NumberFormat lê string como decimal exato.
 *
 * Com os valores ocultos, devolve `R$ ••••`. Fica aqui, e não em cada tela, para um texto novo já nascer protegido. O
 * App redesenha as telas quando a escolha muda.
 */
export function formatarMoeda(valor: number | string): string {
  if (valoresOcultos()) return MOEDA_OCULTA;
  return moeda.format(typeof valor === 'string' ? (valor as Intl.StringNumericLiteral) : valor);
}

/** "R$ 1,5 mil", para os eixos dos gráficos. */
export function formatarMoedaCurta(valor: number): string {
  return valoresOcultos() ? '••••' : moedaCurta.format(valor);
}

/** Recebe uma data ISO (ex.: "2026-12-01") e devolve "01/12/2026". */
export function formatarData(iso: string): string {
  return data.format(new Date(iso));
}

/** "2026-12-31" → "31/12" */
export function formatarDiaEMes(iso: string): string {
  return diaEMes.format(new Date(iso));
}

/** "2026-12-28" → "segunda-feira" */
export function formatarDiaDaSemana(iso: string): string {
  return diaDaSemana.format(new Date(iso));
}
