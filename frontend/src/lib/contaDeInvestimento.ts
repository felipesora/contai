/**
 * Recorrência e cartão de antes da ADR 0030 podem estar ligados a um investimento, que o backend agora recusa. A conta
 * vem só com o nome e se está arquivada: se não está, e não aparece entre as ativas, é um investimento.
 */
export function ehContaDeInvestimento(
  conta: { id: string; arquivada: boolean } | null | undefined,
  ativas: { id: string }[],
): boolean {
  return !!conta && !conta.arquivada && !ativas.some((c) => c.id === conta.id);
}
