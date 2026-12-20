import { descreverRegra, erroDoNumero, fraseDoAjuste } from './regraDeData';

describe('fraseDoAjuste', () => {
  it('dia fixo e último dia: receita antecipa, despesa adia', () => {
    expect(fraseDoAjuste('RECEITA', 'DIA_FIXO')).toBe('Se cair em dia sem banco, antecipa.');
    expect(fraseDoAjuste('RECEITA', 'ULTIMO_DIA')).toBe('Se cair em dia sem banco, antecipa.');
    expect(fraseDoAjuste('DESPESA', 'DIA_FIXO')).toBe(
      'Se cair em dia sem banco, passa para o próximo dia útil.',
    );
    expect(fraseDoAjuste('DESPESA', 'ULTIMO_DIA')).toBe(
      'Se cair em dia sem banco, passa para o próximo dia útil.',
    );
  });

  it('dia útil: o sábado conta só na receita', () => {
    expect(fraseDoAjuste('RECEITA', 'DIA_UTIL')).toBe('Sábado conta como dia útil.');
    expect(fraseDoAjuste('DESPESA', 'DIA_UTIL')).toBe('Sábado não conta como dia útil.');
  });
});

describe('descreverRegra', () => {
  it('dia fixo, dia útil e último dia', () => {
    expect(descreverRegra({ tipo: 'DIA_FIXO', numero: 10 })).toBe('todo dia 10');
    expect(descreverRegra({ tipo: 'DIA_UTIL', numero: 5 })).toBe('5º dia útil');
    expect(descreverRegra({ tipo: 'ULTIMO_DIA', numero: null })).toBe('último dia do mês');
  });
});

describe('erroDoNumero', () => {
  it('dia fixo vai de 1 a 31, dia útil de 1 a 15, e o último dia não pede número', () => {
    expect(erroDoNumero('DIA_FIXO', '31')).toBeNull();
    expect(erroDoNumero('DIA_FIXO', '32')).toBe('Informe um dia de 1 a 31.');
    expect(erroDoNumero('DIA_UTIL', '15')).toBeNull();
    expect(erroDoNumero('DIA_UTIL', '')).toBe('Informe um dia útil de 1 a 15.');
    expect(erroDoNumero('ULTIMO_DIA', '')).toBeNull();
  });
});
