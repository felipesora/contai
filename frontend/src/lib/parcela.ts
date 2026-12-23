/**
 * `parcela` e `parcelas` contam só o que está no app; `parcelasAnteriores` são as da compra original que vieram antes,
 * e servem só para mostrar (ADR 0027).
 */
type Numeracao = { parcela: number; parcelas: number; parcelasAnteriores: number };

/** "7 de 10", com o número da compra original. Null à vista. */
export function numeroDaParcela({ parcela, parcelas, parcelasAnteriores }: Numeracao) {
  const total = parcelas + parcelasAnteriores;
  return total > 1 ? `${parcela + parcelasAnteriores}\u00a0de\u00a0${total}` : null;
}
