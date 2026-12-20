import { esquemaAjustarData } from './esquemasPrevisto';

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
