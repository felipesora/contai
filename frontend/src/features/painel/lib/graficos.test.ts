import { gastoFalso, mesesFalsos } from '@/features/painel/test/backendPainel';
import {
  barrasDasCategorias,
  barrasDoMes,
  fracao,
  linhasDoAno,
  linkDaCategoria,
  marcasDoEixo,
  pontosDaLinha,
  topoDaEscala,
  xDoMes,
} from '@/features/painel/lib/graficos';
import type { Mes } from '@/lib/mes';

/** Um ano no passado, com dado até o mês `ate` (1 a 12) e nulo depois, como um ano corrente. */
function anoAte(ate: number) {
  return mesesFalsos(2020).map((item, i) =>
    i < ate
      ? { ...item, receitas: '1000.00', despesas: '500.00', investimentos: '100.00' }
      : { ...item, receitas: null, despesas: null, investimentos: null },
  );
}

describe('topoDaEscala', () => {
  it('é o maior valor', () => {
    expect(topoDaEscala([10, 30, 20])).toBe(30);
  });

  it('arredondado, sobe até um número redondo', () => {
    expect(topoDaEscala([3400], { arredondar: true })).toBe(5000);
    expect(topoDaEscala([1800], { arredondar: true })).toBe(2000);
    expect(topoDaEscala([2100], { arredondar: true })).toBe(2500);
    expect(topoDaEscala([1000], { arredondar: true })).toBe(1000);
    expect(topoDaEscala([0.5], { arredondar: true })).toBe(0.5);
  });

  it('com tudo zero, é null: não há escala para dividir', () => {
    expect(topoDaEscala([0, 0, 0])).toBeNull();
    expect(topoDaEscala([0, 0, 0], { arredondar: true })).toBeNull();
  });

  it('com um valor só, ele é o topo', () => {
    expect(topoDaEscala([250])).toBe(250);
  });

  it('ignora os nulos do fim e os negativos', () => {
    expect(topoDaEscala([100, 200, null, null])).toBe(200);
    expect(topoDaEscala([null, null])).toBeNull();
    expect(topoDaEscala([-50, null])).toBeNull();
  });
});

describe('fracao', () => {
  it('vai de 0 a 1, e negativo não tem barra', () => {
    expect(fracao(50, 200)).toBe(0.25);
    expect(fracao(200, 200)).toBe(1);
    expect(fracao(0, 200)).toBe(0);
    expect(fracao(-30, 200)).toBe(0);
  });
});

describe('marcasDoEixo', () => {
  it('zero, metade e topo', () => {
    expect(marcasDoEixo(5000)).toEqual([0, 2500, 5000]);
  });
});

describe('barrasDoMes', () => {
  const item = {
    mes: '2020-03' as Mes,
    receitas: '4000.00',
    despesas: '3000.00',
    investimentos: '0.00',
  };

  it('as três na mesma escala, com o valor da API', () => {
    const resultado = barrasDoMes(item);
    expect(resultado).toEqual({
      estado: 'pronto',
      barras: [
        { serie: 'receitas', valor: '4000.00', fracao: 1 },
        { serie: 'despesas', valor: '3000.00', fracao: 0.75 },
        { serie: 'investimentos', valor: '0.00', fracao: 0 },
      ],
    });
  });

  it('mês sem nada é vazio', () => {
    expect(barrasDoMes({ ...item, receitas: '0.00', despesas: '0.00' })).toEqual({
      estado: 'vazio',
    });
  });

  it('mês futuro, com os três nulos, ainda não começou', () => {
    expect(barrasDoMes({ ...item, receitas: null, despesas: null, investimentos: null })).toEqual({
      estado: 'futuro',
    });
  });
});

describe('barrasDasCategorias', () => {
  it('pago e previsto em sequência, na escala da maior soma, com o total somado em centavos', () => {
    const [mercado, aluguel] = barrasDasCategorias([
      gastoFalso('Aluguel', '0.00', '1500.00'),
      gastoFalso('Mercado', '1000.10', '1999.90'),
    ]);
    expect(mercado).toMatchObject({
      chave: 'cat-Mercado',
      nome: 'Mercado',
      total: '3000.00',
      negativo: false,
    });
    expect(mercado.fracaoPago).toBeCloseTo(1000.1 / 3000);
    expect(mercado.fracaoPrevisto).toBeCloseTo(1999.9 / 3000);
    expect(aluguel).toMatchObject({ total: '1500.00', fracaoPago: 0, fracaoPrevisto: 0.5 });
  });

  it('"Sem categoria" fica no meio das outras, pela soma', () => {
    const barras = barrasDasCategorias([
      gastoFalso('Mercado', '900.00'),
      gastoFalso(null, '500.00'),
      gastoFalso('Lazer', '100.00'),
    ]);
    expect(barras.map((b) => b.nome)).toEqual(['Mercado', 'Sem categoria', 'Lazer']);
    expect(barras[1].chave).toBe('sem');
  });

  it('negativa mostra o número, sem barra, e vai para o fim', () => {
    const barras = barrasDasCategorias([
      gastoFalso('Estorno', '-80.00'),
      gastoFalso('Mercado', '200.00'),
    ]);
    expect(barras[1]).toMatchObject({
      nome: 'Estorno',
      total: '-80.00',
      negativo: true,
      fracaoPago: 0,
      fracaoPrevisto: 0,
    });
  });

  it('com mais de 8, mantém todas, para o "Ver todas"', () => {
    const gastos = Array.from({ length: 11 }, (_, i) => gastoFalso(`C${i}`, `${100 - i}.00`));
    expect(barrasDasCategorias(gastos)).toHaveLength(11);
  });
});

describe('linkDaCategoria', () => {
  it('leva para Lançamentos com o mês, as despesas e a categoria', () => {
    expect(linkDaCategoria('2027-01', 'cat-1')).toBe(
      '/lancamentos?mes=2027-01&tipo=DESPESA&categoria=cat-1',
    );
    expect(linkDaCategoria('2027-01', 'sem')).toBe(
      '/lancamentos?mes=2027-01&tipo=DESPESA&categoria=sem',
    );
  });
});

describe('linhasDoAno', () => {
  it('com um mês só, cada série é um ponto', () => {
    const linhas = linhasDoAno(anoAte(1))!;
    expect(linhas.ultimoIndice).toBe(0);
    expect(linhas.pontos.receitas).toEqual([{ indice: 0, x: xDoMes(0), y: 0 }]);
    expect(linhas.pontos.despesas).toHaveLength(1);
  });

  it('com cinco meses, a linha para em maio: mês futuro é nulo, e não zero', () => {
    const linhas = linhasDoAno(anoAte(5))!;
    expect(linhas.ultimoIndice).toBe(4);
    expect(linhas.pontos.receitas.map((p) => p.indice)).toEqual([0, 1, 2, 3, 4]);
    expect(linhas.topo).toBe(1000);
    expect(linhas.pontos.despesas[0].y).toBe(50);
  });

  it('com doze meses, vai até dezembro', () => {
    const linhas = linhasDoAno(anoAte(12))!;
    expect(linhas.ultimoIndice).toBe(11);
    expect(linhas.pontos.investimentos).toHaveLength(12);
    expect(pontosDaLinha(linhas.pontos.receitas.slice(0, 2))).toBe(`${xDoMes(0)},0 ${xDoMes(1)},0`);
  });

  it('com tudo zero ou nulo, não tem linha', () => {
    expect(linhasDoAno(mesesFalsos(2020))).toBeNull();
    expect(linhasDoAno(anoAte(0))).toBeNull();
  });
});
