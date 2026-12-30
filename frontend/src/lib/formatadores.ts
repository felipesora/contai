import { paraCentavos, type ValorApi } from '@/lib/dinheiro';
import { valoresOcultos } from '@/lib/valoresOcultos';

const moeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

const moedaCurta = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
  notation: 'compact',
  maximumFractionDigits: 1,
});

const moedaSemCentavos = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
  maximumFractionDigits: 0,
});

export const MOEDA_OCULTA = 'R$ ••••';

// timeZone UTC: sem isso, "2026-12-01" vira 30/11 no fuso do Brasil (-3h).
const data = new Intl.DateTimeFormat('pt-BR', { timeZone: 'UTC' });
const diaEMes = new Intl.DateTimeFormat('pt-BR', {
  day: '2-digit',
  month: '2-digit',
  timeZone: 'UTC',
});
const diaPorExtenso = new Intl.DateTimeFormat('pt-BR', {
  day: 'numeric',
  month: 'long',
  timeZone: 'UTC',
});
const diaPorExtensoComAno = new Intl.DateTimeFormat('pt-BR', {
  day: 'numeric',
  month: 'long',
  year: 'numeric',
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

/**
 * "R$ 1.750", sempre para baixo: a estimativa não pode parecer melhor do que é, e -0,40 vira "-R$ 1", e não "-R$ 0".
 */
export function formatarMoedaSemCentavos(valor: ValorApi): string {
  if (valoresOcultos()) return MOEDA_OCULTA;
  const centavos = paraCentavos(valor);
  const reais = centavos / 100n;
  return moedaSemCentavos.format(centavos < 0n && centavos % 100n !== 0n ? reais - 1n : reais);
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

/** "2027-01-06" → "6 de janeiro", com o ano quando não é o de `hoje`. */
export function formatarDiaPorExtenso(iso: string, hoje: string): string {
  const mesmoAno = iso.slice(0, 4) === hoje.slice(0, 4);
  return (mesmoAno ? diaPorExtenso : diaPorExtensoComAno).format(new Date(iso));
}

/** "2026-12-28" → "segunda-feira" */
export function formatarDiaDaSemana(iso: string): string {
  return diaDaSemana.format(new Date(iso));
}
