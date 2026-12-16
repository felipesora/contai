import { hojeIso, mesDaData } from './datas';

describe('hojeIso', () => {
  it('usa o dia local, com mês e dia de dois dígitos', () => {
    expect(hojeIso(new Date(2026, 0, 5, 23, 30))).toBe('2026-01-05');
  });
});

describe('mesDaData', () => {
  it('pega o mês de uma data ISO', () => {
    expect(mesDaData('2026-12-05')).toBe('2026-12');
  });
});
