import type { Mes } from './mes';

/** Data de hoje no fuso do navegador, no formato ISO da API ("2026-12-15"). */
export function hojeIso(hoje = new Date()): string {
  const mes = String(hoje.getMonth() + 1).padStart(2, '0');
  const dia = String(hoje.getDate()).padStart(2, '0');
  return `${hoje.getFullYear()}-${mes}-${dia}`;
}

/** "2026-12-05" → "2026-12" */
export function mesDaData(iso: string): Mes {
  return iso.slice(0, 7) as Mes;
}
