import { descreverQuando } from './descricoes';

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
