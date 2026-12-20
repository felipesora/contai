import { inicioSugerido, parametrosDaPrimeiraData, textoDaPrimeiraData } from './primeiraData';

const base = {
  tipo: 'RECEITA' as const,
  saiDe: 'CONTA' as const,
  frequencia: 'MENSAL' as const,
  mesDoAno: '1',
  tipoRegra: 'DIA_UTIL' as const,
  numeroRegra: '5',
  inicio: '2026-12',
};

describe('parametrosDaPrimeiraData', () => {
  it('mensal no dia útil: sem o mês do ano', () => {
    expect(parametrosDaPrimeiraData(base)).toEqual({
      tipo: 'RECEITA',
      frequencia: 'MENSAL',
      regraTipo: 'DIA_UTIL',
      regraNumero: '5',
      inicio: '2026-12',
    });
  });

  it('anual no último dia: com o mês do ano e sem o número', () => {
    expect(
      parametrosDaPrimeiraData({
        ...base,
        frequencia: 'ANUAL',
        tipoRegra: 'ULTIMO_DIA',
        numeroRegra: '',
      }),
    ).toEqual({
      tipo: 'RECEITA',
      frequencia: 'ANUAL',
      mesDoAno: '1',
      regraTipo: 'ULTIMO_DIA',
      inicio: '2026-12',
    });
  });

  it('regra incompleta ou fora do limite não busca', () => {
    expect(parametrosDaPrimeiraData({ ...base, numeroRegra: '' })).toBeNull();
    expect(parametrosDaPrimeiraData({ ...base, numeroRegra: '16' })).toBeNull();
    expect(
      parametrosDaPrimeiraData({ ...base, tipoRegra: 'DIA_FIXO', numeroRegra: '32' }),
    ).toBeNull();
    expect(
      parametrosDaPrimeiraData({ ...base, tipoRegra: 'DIA_FIXO', numeroRegra: '1a' }),
    ).toBeNull();
    expect(
      parametrosDaPrimeiraData({ ...base, tipoRegra: 'DIA_FIXO', numeroRegra: '31' }),
    ).not.toBeNull();
  });
});

describe('textoDaPrimeiraData', () => {
  it('ainda não passou: só a data', () => {
    expect(
      textoDaPrimeiraData({ mesReferencia: '2027-01', data: '2027-01-07', jaPassou: false }),
    ).toBe('A primeira cai em 07/01/2027.');
  });

  it('já passou: avisa do atrasado e sugere o mês seguinte', () => {
    const primeira = { mesReferencia: '2026-12' as const, data: '2026-12-04', jaPassou: true };
    expect(textoDaPrimeiraData(primeira)).toBe(
      'A primeira seria em 04/12/2026, que já passou, e vai aparecer como atrasada. Se você já lançou esse valor, comece em janeiro de 2027.',
    );
    expect(inicioSugerido(primeira)).toBe('2027-01');
  });
});
