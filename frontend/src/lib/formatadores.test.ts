import { formatarData, formatarMoeda } from './formatadores';

// O Intl usa espaço não separável (código U+00A0) entre "R$" e o número.
describe('formatarMoeda', () => {
  it('formata em BRL com separador de milhar', () => {
    expect(formatarMoeda(1234.56)).toBe('R$ 1.234,56');
  });

  it('aceita valor em string (BigDecimal no JSON)', () => {
    expect(formatarMoeda('10.5')).toBe('R$ 10,50');
  });

  it('formata string grande sem perder centavos', () => {
    expect(formatarMoeda('9999999999.99')).toBe('R$\u00a09.999.999.999,99');
  });

  it('formata negativos', () => {
    expect(formatarMoeda(-7)).toBe('-R$ 7,00');
  });
});

describe('formatarData', () => {
  it('formata em pt-BR sem voltar um dia por causa do fuso', () => {
    expect(formatarData('2026-12-01')).toBe('01/12/2026');
  });
});
