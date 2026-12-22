import { agruparPorDia, hojeEmSaoPaulo, tituloDoDia } from '@/features/conta/lib/agruparPorDia';

describe('agruparPorDia', () => {
  it('junta os do mesmo dia sem mudar a ordem', () => {
    const itens = [
      { id: 'a', data: '2026-12-22' },
      { id: 'b', data: '2026-12-22' },
      { id: 'c', data: '2026-12-20' },
    ];
    const grupos = agruparPorDia(itens, (item) => item.data);
    expect(grupos.map((g) => [g.data, g.itens.map((i) => i.id)])).toEqual([
      ['2026-12-22', ['a', 'b']],
      ['2026-12-20', ['c']],
    ]);
  });

  it('sem itens, nenhum grupo', () => {
    expect(agruparPorDia([], () => '')).toEqual([]);
  });
});

describe('tituloDoDia', () => {
  it.each([
    { data: '2026-12-22', hoje: '2026-12-22', titulo: 'Hoje' },
    { data: '2026-12-21', hoje: '2026-12-22', titulo: 'Ontem' },
    { data: '2026-12-18', hoje: '2026-12-22', titulo: 'Sexta, 18 de dezembro' },
    { data: '2026-12-19', hoje: '2026-12-22', titulo: 'Sábado, 19 de dezembro' },
    // Mês e ano virando
    { data: '2026-11-30', hoje: '2026-12-01', titulo: 'Ontem' },
    { data: '2026-12-31', hoje: '2027-01-01', titulo: 'Ontem' },
    { data: '2026-12-30', hoje: '2027-01-01', titulo: 'Quarta, 30 de dezembro de 2026' },
    { data: '2027-01-05', hoje: '2026-12-22', titulo: 'Terça, 5 de janeiro de 2027' },
  ])('$data, em $hoje: $titulo', ({ data, hoje, titulo }) => {
    expect(tituloDoDia(data, hoje)).toBe(titulo);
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
