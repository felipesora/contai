import type { Mes } from './mes';

/** Data de hoje no fuso do navegador, no formato ISO da API ("2026-12-15"). */
export function hojeIso(hoje = new Date()): string {
  const mes = String(hoje.getMonth() + 1).padStart(2, '0');
  const dia = String(hoje.getDate()).padStart(2, '0');
  return `${hoje.getFullYear()}-${mes}-${dia}`;
}

// sv-SE escreve a data como a API: "2026-12-22"
const diaEmSaoPaulo = new Intl.DateTimeFormat('sv-SE', { timeZone: 'America/Sao_Paulo' });

/** O dia de hoje para o backend (Calendario.java), que pode não ser o do navegador de quem está em outro fuso. */
export function hojeEmSaoPaulo(agora = new Date()): string {
  return diaEmSaoPaulo.format(agora);
}

const MS_POR_DIA = 86_400_000;

/** Quantos dias vão de uma data ISO a outra. Sem hora, o JavaScript lê a data em UTC, em que todo dia tem 24 horas. */
export function diasEntre(inicio: string, fim: string): number {
  return Math.round((Date.parse(fim) - Date.parse(inicio)) / MS_POR_DIA);
}

/** "2026-12-05" → "2026-12" */
export function mesDaData(iso: string): Mes {
  return iso.slice(0, 7) as Mes;
}
