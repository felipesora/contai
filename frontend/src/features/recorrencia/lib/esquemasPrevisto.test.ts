import { hojeIso } from '@/lib/datas';
import { esquemaAjustarData, esquemaConfirmar } from './esquemasPrevisto';

describe('esquemaConfirmar', () => {
  const valido = { valor: '4.000,00', data: '2026-12-01', contaId: 'c-1', jaEstavaNoSaldo: 'nao' };

  it('aceita o previsto preenchido', () => {
    expect(esquemaConfirmar.safeParse(valido).success).toBe(true);
  });

  it('pede a conta e recusa data futura', () => {
    expect(esquemaConfirmar.safeParse({ ...valido, contaId: '' }).success).toBe(false);
    expect(esquemaConfirmar.safeParse({ ...valido, data: '2999-01-01' }).success).toBe(false);
    expect(esquemaConfirmar.safeParse({ ...valido, data: hojeIso() }).success).toBe(true);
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
