export type GrupoDoDia<T> = { data: string; itens: T[] };

/** Junta os itens seguidos da mesma data, sem mudar a ordem: a lista já chega do mais novo para o mais antigo. */
export function agruparPorDia<T>(itens: T[], dataDe: (item: T) => string): GrupoDoDia<T>[] {
  const grupos: GrupoDoDia<T>[] = [];
  for (const item of itens) {
    const data = dataDe(item);
    const ultimo = grupos.at(-1);
    if (ultimo?.data === data) ultimo.itens.push(item);
    else grupos.push({ data, itens: [item] });
  }
  return grupos;
}

// UTC porque a data não tem hora: em outro fuso, viraria o dia anterior
const diaDaSemana = new Intl.DateTimeFormat('pt-BR', { weekday: 'long', timeZone: 'UTC' });
const diaEMes = new Intl.DateTimeFormat('pt-BR', {
  day: 'numeric',
  month: 'long',
  timeZone: 'UTC',
});

function vespera(iso: string): string {
  const data = new Date(iso);
  data.setUTCDate(data.getUTCDate() - 1);
  return data.toISOString().slice(0, 10);
}

/** "Hoje", "Ontem" ou "Sexta, 18 de dezembro"; com o ano quando não é o de hoje. */
export function tituloDoDia(iso: string, hoje: string): string {
  if (iso === hoje) return 'Hoje';
  if (iso === vespera(hoje)) return 'Ontem';
  const data = new Date(iso);
  const semana = diaDaSemana.format(data).replace('-feira', '');
  const ano = iso.slice(0, 4);
  return [
    `${semana[0].toUpperCase()}${semana.slice(1)}, ${diaEMes.format(data)}`,
    ano !== hoje.slice(0, 4) && ` de ${ano}`,
  ]
    .filter(Boolean)
    .join('');
}
