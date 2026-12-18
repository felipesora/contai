/** Sem acento, em minúsculas e sem espaço nas pontas: "  João " e "joao" ficam iguais. */
export function normalizarTexto(texto: string): string {
  return texto
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()
    .trim();
}
