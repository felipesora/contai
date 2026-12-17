import {
  deCentavos,
  ehNegativo,
  lerValorDigitado,
  negar,
  paraCentavos,
  somar,
  valorParaDigitar,
} from './dinheiro';

describe('paraCentavos e deCentavos', () => {
  it('convertem nos dois sentidos sem perder centavos', () => {
    expect(paraCentavos('4100.00')).toBe(410000n);
    expect(paraCentavos('-120.5')).toBe(-12050n);
    expect(paraCentavos('7')).toBe(700n);
    expect(deCentavos(-12050n)).toBe('-120.50');
    expect(deCentavos(5n)).toBe('0.05');
    expect(deCentavos(-5n)).toBe('-0.05');
  });

  it('recusa texto fora do formato da API', () => {
    expect(() => paraCentavos('4.100,00')).toThrow();
  });
});

describe('somar', () => {
  it('soma sem erro de ponto flutuante', () => {
    expect(somar(['0.10', '0.20'])).toBe('0.30');
    expect(somar(['4100.00', '-120.50', '9999999999.99'])).toBe('10000003979.49');
  });

  it('lista vazia dá zero', () => {
    expect(somar([])).toBe('0.00');
  });
});

describe('negar e ehNegativo', () => {
  it('trocam e conferem o sinal', () => {
    expect(negar('10.00')).toBe('-10.00');
    expect(negar('-10.00')).toBe('10.00');
    expect(ehNegativo('-0.01')).toBe(true);
    expect(ehNegativo('0.00')).toBe(false);
  });
});

describe('lerValorDigitado', () => {
  it.each([
    ['4100', '4100.00'],
    ['4100,5', '4100.50'],
    ['4100,50', '4100.50'],
    ['4100.50', '4100.50'],
    ['4.100', '4100.00'],
    ['4.100,50', '4100.50'],
    ['1.234.567,89', '1234567.89'],
    ['R$ 10,00', '10.00'],
    [' 0,99 ', '0.99'],
    ['007', '7.00'],
  ])('lê "%s" como %s', (texto, esperado) => {
    expect(lerValorDigitado(texto)).toBe(esperado);
  });

  it.each(['', 'abc', '10,123', '4.10.0', '1,2,3', '12345678901'])('recusa "%s"', (texto) => {
    expect(lerValorDigitado(texto)).toBeNull();
  });

  it('só aceita negativo quando pedido', () => {
    expect(lerValorDigitado('-50,00')).toBeNull();
    expect(lerValorDigitado('-50,00', { permitirNegativo: true })).toBe('-50.00');
  });
});

describe('valorParaDigitar', () => {
  it('tira o sinal e troca o ponto pela vírgula', () => {
    expect(valorParaDigitar('-1234.50')).toBe('1234,50');
    expect(valorParaDigitar('300.00')).toBe('300,00');
  });

  it('volta ao mesmo valor ao ler de novo', () => {
    expect(lerValorDigitado(valorParaDigitar('-120.05'))).toBe('120.05');
  });
});
