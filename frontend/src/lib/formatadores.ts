const moeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

// timeZone UTC: sem isso, "2026-12-01" vira 30/11 no fuso do Brasil (-3h).
const data = new Intl.DateTimeFormat('pt-BR', { timeZone: 'UTC' });

/** Aceita string porque valores BigDecimal podem chegar como texto no JSON. */
export function formatarMoeda(valor: number | string): string {
  return moeda.format(Number(valor));
}

/** Recebe uma data ISO (ex.: "2026-12-01") e devolve "01/12/2026". */
export function formatarData(iso: string): string {
  return data.format(new Date(iso));
}
