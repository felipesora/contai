import { formatarMes, mesAtual, somarMeses } from './mes';

describe('mes', () => {
  it('mesAtual usa zero à esquerda', () => {
    expect(mesAtual(new Date(2026, 2, 15))).toBe('2026-03');
  });

  it('somarMeses atravessa a virada do ano', () => {
    expect(somarMeses('2026-12', 1)).toBe('2027-01');
    expect(somarMeses('2026-01', -1)).toBe('2025-12');
  });

  it('formatarMes escreve o nome do mês', () => {
    expect(formatarMes('2026-12')).toBe('dezembro de 2026');
  });
});
