import {
  COMPRA_VAZIA,
  esquemaDaCompra,
  lerPedido,
  mesmoPedido,
  type FormDaCompra,
} from '@/features/painel/lib/esquemaPossoComprar';

const CARTOES = [{ id: 'k-1' }, { id: 'k-2' }];
const form = (dados: Partial<FormDaCompra>) => ({ ...COMPRA_VAZIA, ...dados });
const erros = (dados: Partial<FormDaCompra>) =>
  esquemaDaCompra.safeParse(form(dados)).error?.issues.map((e) => [e.path[0], e.message]) ?? [];

describe('esquemaDaCompra', () => {
  it.each(['', '0', '0,00', 'abc', '-10'])('valor %j pede o valor', (valor) => {
    expect(erros({ valor })).toEqual([
      ['valor', 'Digite o valor da compra, por exemplo 2.000,00.'],
    ]);
  });

  it('preço à vista: vazio e igual valem; maior, zero e inválido, não', () => {
    const doPreco = (valorAVista: string) => erros({ valor: '2.000,00', valorAVista });
    expect(doPreco('')).toEqual([]);
    expect(doPreco('2000')).toEqual([]);
    expect(doPreco('2000,01')).toEqual([
      ['valorAVista', 'O preço à vista não pode ser maior que o valor da compra.'],
    ]);
    const confira = [['valorAVista', 'Confira o preço à vista, ou deixe em branco.']];
    expect(doPreco('0')).toEqual(confira);
    expect(doPreco('abc')).toEqual(confira);
  });
});

describe('lerPedido', () => {
  it('no formato da API', () => {
    expect(
      lerPedido(
        form({ valor: '2.000', valorAVista: '1900,5', parcelasMaximas: '6', cartaoId: 'k-2' }),
        CARTOES,
      ),
    ).toEqual({ valor: '2000.00', valorAVista: '1900.50', parcelasMaximas: 6, cartaoId: 'k-2' });
  });

  it('o cartão que saiu da lista dá lugar ao primeiro; sem cartões, vai sem', () => {
    const digitado = form({ valor: '10', cartaoId: 'k-9' });
    expect(lerPedido(digitado, CARTOES)?.cartaoId).toBe('k-1');
    expect(lerPedido(digitado, [])?.cartaoId).toBeNull();
  });

  it('null enquanto é inválido', () => expect(lerPedido(form({ valor: '' }), [])).toBeNull());
});

it('escrever o mesmo valor de outro jeito é o mesmo pedido', () => {
  const pedido = (valor: string) => lerPedido(form({ valor }), CARTOES);
  expect(mesmoPedido(pedido('2000'), pedido('2.000,00'))).toBe(true);
  expect(mesmoPedido(pedido('2000'), pedido('2001'))).toBe(false);
  expect(mesmoPedido(pedido('2000'), null)).toBe(false);
});
