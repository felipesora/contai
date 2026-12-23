import { numeroDaParcela } from '@/lib/parcela';

describe('numeroDaParcela', () => {
  it.each([
    [{ parcela: 1, parcelas: 4, parcelasAnteriores: 6 }, '7 de 10'],
    [{ parcela: 1, parcelas: 1, parcelasAnteriores: 2 }, '3 de 3'],
    [{ parcela: 2, parcelas: 3, parcelasAnteriores: 0 }, '2 de 3'],
    [{ parcela: 1, parcelas: 1, parcelasAnteriores: 0 }, null],
  ])('%o → %s', (compra, texto) => {
    expect(numeroDaParcela(compra)?.replaceAll('\u00a0', ' ') ?? null).toBe(texto);
  });
});
