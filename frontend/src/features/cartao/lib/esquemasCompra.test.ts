import { estornoDoEstado } from '@/features/cartao/lib/esquemasCompra';

describe('estornoDoEstado', () => {
  const base = { descricao: 'Mercado', categoriaId: 'cat-1' };

  it('lê a compra de origem', () => {
    const compra = { valor: '-2900.00', parcelas: 3, parcelasAnteriores: 0 };
    expect(estornoDoEstado({ estorno: { ...base, compra } })).toEqual({ ...base, compra });
  });

  it.each([
    ['sem a compra', undefined],
    ['valor que não é da API', { valor: 'R$ 10', parcelas: 1, parcelasAnteriores: 0 }],
    ['parcelas inválidas', { valor: '-10.00', parcelas: 0, parcelasAnteriores: 0 }],
    ['outra coisa', 'x'],
  ])('%s: perde só a dica, e não a descrição nem a categoria', (_, compra) => {
    const lido = estornoDoEstado({ estorno: { ...base, compra } });
    expect(lido).toMatchObject(base);
    expect(lido?.compra).toBeUndefined();
  });

  it.each([null, undefined, 'x', {}, { estorno: { descricao: 1 } }])('%j não é estorno', (e) => {
    expect(estornoDoEstado(e)).toBeUndefined();
  });
});
