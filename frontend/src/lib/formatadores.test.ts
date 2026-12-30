import {
  formatarData,
  formatarDiaDaSemana,
  formatarDiaEMes,
  formatarDiaPorExtenso,
  formatarMoeda,
  formatarMoedaSemCentavos,
} from './formatadores';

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

describe('formatarDiaEMes', () => {
  it('mostra dia e mês com dois dígitos, sem voltar um dia por causa do fuso', () => {
    expect(formatarDiaEMes('2026-12-31')).toBe('31/12');
    expect(formatarDiaEMes('2027-01-02')).toBe('02/01');
  });
});

describe('formatarDiaDaSemana', () => {
  it('não volta um dia por causa do fuso', () => {
    expect(formatarDiaDaSemana('2026-12-28')).toBe('segunda-feira');
    expect(formatarDiaDaSemana('2026-12-27')).toBe('domingo');
  });
});

describe('formatarMoedaSemCentavos', () => {
  it.each([
    ['1750.99', 'R$ 1.750'],
    ['0.00', 'R$ 0'],
    ['-12.00', '-R$ 12'],
    ['-12.01', '-R$ 13'],
    ['-0.40', '-R$ 1'],
  ])('%s vira %s, sempre para baixo', (valor, texto) => {
    expect(formatarMoedaSemCentavos(valor).replace(/\s/g, ' ')).toBe(texto);
  });
});

describe('formatarDiaPorExtenso', () => {
  it('só mostra o ano quando não é o atual', () => {
    expect(formatarDiaPorExtenso('2027-01-06', '2027-03-01')).toBe('6 de janeiro');
    expect(formatarDiaPorExtenso('2027-01-06', '2026-12-30')).toBe('6 de janeiro de 2027');
  });
});
