import { descreverQuando, fraseDoAjuste } from './descricoes';

describe('descreverQuando', () => {
  const mensal = { frequencia: 'MENSAL' as const, mesDoAno: null };
  const anual = { frequencia: 'ANUAL' as const, mesDoAno: 1 };

  it('mensal: dia fixo, dia útil e último dia', () => {
    expect(descreverQuando({ ...mensal, regra: { tipo: 'DIA_FIXO', numero: 10 } })).toBe(
      'todo dia 10',
    );
    expect(descreverQuando({ ...mensal, regra: { tipo: 'DIA_UTIL', numero: 5 } })).toBe(
      '5º dia útil',
    );
    expect(descreverQuando({ ...mensal, regra: { tipo: 'ULTIMO_DIA', numero: null } })).toBe(
      'último dia do mês',
    );
  });

  it('anual: diz o mês do ano', () => {
    expect(descreverQuando({ ...anual, regra: { tipo: 'DIA_FIXO', numero: 15 } })).toBe(
      'todo ano, 15 de janeiro',
    );
    expect(descreverQuando({ ...anual, regra: { tipo: 'DIA_UTIL', numero: 2 } })).toBe(
      'todo ano, 2º dia útil de janeiro',
    );
    expect(
      descreverQuando({ ...anual, mesDoAno: 12, regra: { tipo: 'ULTIMO_DIA', numero: null } }),
    ).toBe('todo ano, último dia de dezembro');
  });
});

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
