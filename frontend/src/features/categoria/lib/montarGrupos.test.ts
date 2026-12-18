import { montarGrupos } from '@/features/categoria/lib/montarGrupos';
import { categoriaFalsa, totalFalso } from '@/features/categoria/test/backendCategorias';

const mercado = categoriaFalsa({ id: 'm', nome: 'Mercado' });
const lazer = categoriaFalsa({ id: 'l', nome: 'lazer' });
const salario = categoriaFalsa({ id: 's', nome: 'Salário', tipo: 'RECEITA' });

describe('montarGrupos', () => {
  it('separa despesas e receitas, com zero na ativa sem lançamento e "Sem categoria" por último', () => {
    const [despesas, receitas] = montarGrupos(
      [mercado, lazer, salario],
      [
        totalFalso({ categoria: { id: 'm', nome: 'Mercado', arquivada: false }, total: '-350.00' }),
        totalFalso({ categoria: null, total: '-80.00' }),
      ],
    );

    expect(despesas.titulo).toBe('Despesas');
    expect(despesas.linhas.map((l) => [l.categoria?.nome ?? null, l.total])).toEqual([
      ['lazer', '0.00'],
      ['Mercado', '-350.00'],
      [null, '-80.00'],
    ]);
    expect(despesas.total).toBe('-430.00');
    expect(receitas.titulo).toBe('Receitas');
    expect(receitas.linhas.map((l) => [l.categoria?.nome ?? null, l.total])).toEqual([
      ['Salário', '0.00'],
      [null, '0.00'],
    ]);
    expect(receitas.total).toBe('0.00');
  });

  it('a arquivada só entra quando teve lançamento no mês, marcada como arquivada', () => {
    const [despesas] = montarGrupos(
      [mercado],
      [
        totalFalso({
          categoria: { id: 'a', nome: 'Academia', arquivada: true },
          total: '-99.90',
        }),
      ],
    );

    expect(despesas.linhas.map((l) => l.categoria)).toEqual([
      { id: 'a', nome: 'Academia', arquivada: true },
      { id: 'm', nome: 'Mercado', arquivada: false },
      null,
    ]);
    expect(despesas.total).toBe('-99.90');
  });

  it('soma sem perder centavos', () => {
    const [despesas] = montarGrupos(
      [mercado],
      [
        totalFalso({ categoria: { id: 'm', nome: 'Mercado', arquivada: false }, total: '-0.10' }),
        totalFalso({ categoria: null, total: '-0.20' }),
      ],
    );

    expect(despesas.total).toBe('-0.30');
  });
});
