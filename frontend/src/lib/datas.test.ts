import { diasEntre, hojeEmSaoPaulo, hojeIso, mesDaData } from './datas';

describe('hojeIso', () => {
  it('usa o dia local, com mês e dia de dois dígitos', () => {
    expect(hojeIso(new Date(2026, 0, 5, 23, 30))).toBe('2026-01-05');
  });
});

describe('hojeEmSaoPaulo', () => {
  it.each([
    { agora: '2027-01-01T02:59:00Z', hoje: '2026-12-31' },
    { agora: '2027-01-01T03:00:00Z', hoje: '2027-01-01' },
  ])('$agora é $hoje', ({ agora, hoje }) => {
    expect(hojeEmSaoPaulo(new Date(agora))).toBe(hoje);
  });
});

describe('diasEntre', () => {
  it.each([
    { inicio: '2026-12-23', fim: '2026-12-23', dias: 0 },
    { inicio: '2026-12-22', fim: '2026-12-23', dias: 1 },
    { inicio: '2026-12-31', fim: '2027-01-30', dias: 30 },
    { inicio: '2028-02-28', fim: '2028-03-01', dias: 2 },
  ])('de $inicio a $fim: $dias', ({ inicio, fim, dias }) => {
    expect(diasEntre(inicio, fim)).toBe(dias);
  });
});

describe('mesDaData', () => {
  it('pega o mês de uma data ISO', () => {
    expect(mesDaData('2026-12-05')).toBe('2026-12');
  });
});
