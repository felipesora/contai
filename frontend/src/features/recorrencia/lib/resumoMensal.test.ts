import { resumoMensal } from '@/features/recorrencia/lib/resumoMensal';
import { recorrenciaFalsa } from '@/features/recorrencia/test/backendRecorrencias';
import { somar } from '@/lib/dinheiro';

const HOJE = '2026-12';
const cat = (nome: string, id = nome) => ({ id, nome });
const mensal = (valor: string, categoria: ReturnType<typeof cat> | null = null) =>
  recorrenciaFalsa({ valor, categoria });
const anual = (valor: string, categoria: ReturnType<typeof cat> | null = null) =>
  recorrenciaFalsa({ valor, categoria, frequencia: 'ANUAL', mesDoAno: 3 });

const linhas = (resumo: ReturnType<typeof resumoMensal>) =>
  resumo?.categorias.map(({ categoria, porMes }) => [categoria, porMes]);

describe('resumoMensal', () => {
  it('soma por categoria, da maior para a menor, com a anual dividida por 12 e sem receita', () => {
    const resumo = resumoMensal(
      [
        mensal('-40.00', cat('Assinaturas')),
        mensal('-1500.00', cat('Moradia')),
        anual('-120.00', cat('Assinaturas')),
        mensal('-90.00', cat('Saúde')),
        recorrenciaFalsa({ tipo: 'RECEITA', valor: '4000.00', categoria: cat('Salário') }),
      ],
      HOJE,
    );

    expect(resumo?.total).toBe('1640.00');
    expect(linhas(resumo)).toEqual([
      ['Moradia', '1500.00'],
      ['Saúde', '90.00'],
      ['Assinaturas', '50.00'],
    ]);
    expect(resumo?.categorias.map((c) => c.quantidade)).toEqual([1, 1, 2]);
    expect(resumo?.categorias.map((c) => c.larguraDaBarra)).toEqual([100, 6, 3.3]);
  });

  it.each([
    ['-100.00', '8.33'], // 8,333…
    ['-20.00', '1.67'], // 1,666…
    ['-0.06', '0.01'], // meio centavo sobe
    ['-0.05', '0.00'],
  ])('a anual de %s vale %s por mês', (valor, porMes) => {
    expect(resumoMensal([anual(valor)], HOJE)?.total).toBe(porMes);
  });

  it('divide uma vez por categoria, e a soma das categorias é o total', () => {
    const resumo = resumoMensal(
      [
        // Arredondadas uma a uma, dariam 8,33 + 8,33 = 16,66
        anual('-100.00', cat('Lazer')),
        anual('-100.00', cat('Lazer')),
        anual('-100.00', cat('Saúde')),
        anual('-100.00', cat('Moradia')),
      ],
      HOJE,
    )!;

    expect(linhas(resumo)).toEqual([
      ['Lazer', '16.67'],
      ['Moradia', '8.33'],
      ['Saúde', '8.33'],
    ]);
    expect(resumo.total).toBe('33.33');
    expect(somar(resumo.categorias.map((c) => c.porMes))).toBe(resumo.total);
  });

  it.each([
    ['começa neste mês', { inicio: '2026-12' as const }, true],
    ['começa no mês que vem', { inicio: '2027-01' as const }, false],
    ['termina neste mês', { inicio: '2026-01' as const, fim: '2026-12' as const }, true],
    ['terminou no mês passado', { inicio: '2026-01' as const, fim: '2026-11' as const }, false],
  ])('%s', (_, datas, entra) => {
    expect(resumoMensal([recorrenciaFalsa(datas)], HOJE) !== null).toBe(entra);
  });

  it('"Sem categoria" fica por último, mesmo sendo a maior, e as barras seguem a maior', () => {
    const resumo = resumoMensal([mensal('-1000.00'), mensal('-100.00', cat('Saúde'))], HOJE);

    expect(linhas(resumo)).toEqual([
      ['Saúde', '100.00'],
      [null, '1000.00'],
    ]);
    expect(resumo?.categorias.map((c) => c.larguraDaBarra)).toEqual([10, 100]);
  });

  it('categorias com o mesmo nome e ids diferentes não se juntam', () => {
    const resumo = resumoMensal(
      [mensal('-30.00', cat('Casa', 'a')), mensal('-20.00', cat('Casa', 'b'))],
      HOJE,
    );
    expect(linhas(resumo)).toEqual([
      ['Casa', '30.00'],
      ['Casa', '20.00'],
    ]);
  });

  it('sem despesa, não há resumo', () => {
    expect(resumoMensal([], HOJE)).toBeNull();
    expect(resumoMensal([recorrenciaFalsa({ tipo: 'RECEITA', valor: '1.00' })], HOJE)).toBeNull();
  });

  it('com tudo arredondado para zero, a barra é zero', () => {
    expect(resumoMensal([anual('-0.01')], HOJE)?.categorias[0].larguraDaBarra).toBe(0);
  });
});
