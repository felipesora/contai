import { detalhesDaCompra } from '@/features/conta/lib/comprasPagas';
import { compraPagaFalsa } from '@/features/conta/test/dadosFalsos';

describe('detalhesDaCompra', () => {
  it.each([
    [{ parcelas: 4, parcelasAnteriores: 6 }, 'Roxo, fatura de janeiro · 7 de 10'],
    [{ parcelas: 1, parcelasAnteriores: 2 }, 'Roxo, fatura de janeiro · 3 de 3'],
    [{}, 'Roxo, fatura de janeiro'],
  ])('%o → %s', (dados, texto) => {
    expect(detalhesDaCompra(compraPagaFalsa(dados)).replaceAll('\u00a0', ' ')).toBe(texto);
  });
});
