import { hojeIso } from '@/lib/datas';
import { esquemaAjustarData, esquemaConfirmar } from './esquemasPrevisto';

describe('esquemaConfirmar', () => {
  const valido = {
    valor: '4.000,00',
    data: '2026-12-01',
    contaId: 'c-1',
    jaEstavaAntes: '',
    jaEstavaNoSaldo: 'nao',
  };
  const erros = (dados: object, referencia?: string) =>
    esquemaConfirmar(referencia)
      .safeParse(dados)
      .error?.issues.map((i) => [i.path.join('.'), i.message]);

  it('aceita o previsto preenchido', () => {
    expect(esquemaConfirmar().safeParse(valido).success).toBe(true);
    expect(esquemaConfirmar('2026-12-01').safeParse(valido).success).toBe(true);
  });

  it('pede a conta e recusa data futura', () => {
    expect(esquemaConfirmar().safeParse({ ...valido, contaId: '' }).success).toBe(false);
    expect(esquemaConfirmar().safeParse({ ...valido, data: '2999-01-01' }).success).toBe(false);
    expect(esquemaConfirmar().safeParse({ ...valido, data: hojeIso() }).success).toBe(true);
  });

  it('data anterior à referência pede a resposta', () => {
    expect(erros(valido, '2026-12-19')).toEqual([
      ['jaEstavaAntes', 'Responda se esse valor já estava no saldo.'],
    ]);
    expect(erros({ ...valido, jaEstavaAntes: 'sim' }, '2026-12-19')).toBeUndefined();
  });

  it('com "Não", recusa data anterior à referência', () => {
    expect(erros({ ...valido, jaEstavaAntes: 'nao' }, '2026-12-19')).toEqual([
      ['data', 'Se não estava no saldo, a data precisa ser de 19/12/2026 em diante.'],
    ]);
    const naReferencia = { ...valido, jaEstavaAntes: 'nao', data: '2026-12-19' };
    expect(erros(naReferencia, '2026-12-19')).toBeUndefined();
  });
});

describe('esquemaAjustarData', () => {
  const esquema = esquemaAjustarData({ min: '2026-12-01', max: '2027-02-28' });

  it('aceita as pontas e recusa fora delas', () => {
    expect(esquema.safeParse({ data: '2026-12-01' }).success).toBe(true);
    expect(esquema.safeParse({ data: '2027-02-28' }).success).toBe(true);
    expect(esquema.safeParse({ data: '2026-11-30' }).success).toBe(false);
    expect(esquema.safeParse({ data: '2027-03-01' }).success).toBe(false);
    expect(esquema.safeParse({ data: '' }).success).toBe(false);
  });
});
