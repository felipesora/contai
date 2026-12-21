/** Mês no formato "AAAA-MM" (ex.: "2026-12"). */
export type Mes = `${number}-${string}`;

const FORMATO_MES = /^\d{4}-(0[1-9]|1[0-2])$/;

/** Para o mês que vem na URL, que pode ser qualquer texto. */
export function ehMes(texto: string | null): texto is Mes {
  return texto !== null && FORMATO_MES.test(texto);
}

function montar(ano: number, mes1a12: number): Mes {
  return `${ano}-${String(mes1a12).padStart(2, '0')}`;
}

export function mesAtual(hoje = new Date()): Mes {
  return montar(hoje.getFullYear(), hoje.getMonth() + 1);
}

export function somarMeses(mes: Mes, delta: number): Mes {
  const [ano, m] = mes.split('-').map(Number);
  const d = new Date(Date.UTC(ano, m - 1 + delta, 1));
  return montar(d.getUTCFullYear(), d.getUTCMonth() + 1);
}

const nomeMes = new Intl.DateTimeFormat('pt-BR', {
  month: 'long',
  year: 'numeric',
  timeZone: 'UTC',
});

/** "2026-12" → "dezembro" */
export function nomeDoMesDe(mes: Mes): string {
  return formatarMes(mes).split(' de ')[0];
}

/** "2026-12" → "dezembro de 2026" */
export function formatarMes(mes: Mes): string {
  const [ano, m] = mes.split('-').map(Number);
  return nomeMes.format(new Date(Date.UTC(ano, m - 1, 1)));
}
