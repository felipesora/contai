import type { GastoDaCategoria, MesDoAno } from '@/features/painel/api/painel';
import { SEM_CATEGORIA } from '@/features/conta/lib/filtrosLancamentos';
import { ehNegativo, somar, type ValorApi } from '@/lib/dinheiro';
import type { Mes } from '@/lib/mes';

/*
 * Cálculos de escala dos gráficos do painel. Aqui o valor vira `number`, só para desenhar: o texto na tela vem
 * sempre da string da API (ou da soma em centavos), nunca destes números.
 */

export const SERIES = ['receitas', 'despesas', 'investimentos'] as const;
export type Serie = (typeof SERIES)[number];

export const NOME_DA_SERIE: Record<Serie, string> = {
  receitas: 'Receitas',
  despesas: 'Despesas',
  investimentos: 'Investimentos',
};

/** Classes do Tailwind com a cor de cada série, a mesma nos três gráficos (cores no index.css). */
export const FUNDO_DA_SERIE: Record<Serie, string> = {
  receitas: 'bg-receitas',
  despesas: 'bg-despesas',
  investimentos: 'bg-investimentos',
};

export const TRACO_DA_SERIE: Record<Serie, string> = {
  receitas: 'stroke-receitas',
  despesas: 'stroke-despesas',
  investimentos: 'stroke-investimentos',
};

/**
 * O topo da escala, que começa sempre em zero. Null quando não há nada positivo para desenhar (tudo zero, negativo
 * ou nulo): sem isso, a conta da altura divide por zero. `arredondar` sobe até um número redondo (1, 2, 2,5 ou 5
 * vezes uma potência de 10), para as marcas do eixo.
 */
export function topoDaEscala(
  valores: readonly (number | null)[],
  { arredondar = false } = {},
): number | null {
  const maior = Math.max(
    0,
    ...valores.filter((v): v is number => v !== null && Number.isFinite(v)),
  );
  if (maior <= 0) return null;
  return arredondar ? arredondarParaCima(maior) : maior;
}

function arredondarParaCima(valor: number): number {
  const potencia = 10 ** Math.floor(Math.log10(valor));
  const passo = [1, 2, 2.5, 5, 10].find((m) => m * potencia >= valor)!;
  return passo * potencia;
}

/** De 0 a 1. Negativo vira 0: não tem barra. */
export function fracao(valor: number, topo: number): number {
  if (valor <= 0) return 0;
  return Math.min(1, valor / topo);
}

/** Zero, metade e o topo: as linhas de grade do gráfico do ano. */
export function marcasDoEixo(topo: number): number[] {
  return [0, topo / 2, topo];
}

export type BarraDoMes = { serie: Serie; valor: ValorApi; fracao: number };

export type BarrasDoMes =
  { estado: 'futuro' } | { estado: 'vazio' } | { estado: 'pronto'; barras: BarraDoMes[] };

/** As três barras do mês, na mesma escala. Mês futuro tem os três nulos; mês sem nada, os três zero. */
export function barrasDoMes(item: MesDoAno | undefined): BarrasDoMes {
  if (!item || SERIES.some((serie) => item[serie] === null)) return { estado: 'futuro' };
  const valores = SERIES.map((serie) => ({ serie, valor: item[serie]! }));
  const topo = topoDaEscala(valores.map(({ valor }) => Number(valor)));
  if (topo === null) return { estado: 'vazio' };
  return {
    estado: 'pronto',
    barras: valores.map(({ serie, valor }) => ({
      serie,
      valor,
      fracao: fracao(Number(valor), topo),
    })),
  };
}

export const CATEGORIAS_VISIVEIS = 8;

export type BarraDaCategoria = {
  /** Id da categoria, ou {@link SEM_CATEGORIA}. */
  chave: string;
  nome: string;
  /** O nome como vem da API, para o ícone. Null no "Sem categoria". */
  categoria: string | null;
  pago: ValorApi;
  previsto: ValorApi;
  total: ValorApi;
  /** Estorno maior que as compras: mostra o número, sem barra. */
  negativo: boolean;
  fracaoPago: number;
  fracaoPrevisto: number;
};

/**
 * Da maior soma para a menor, com o "Sem categoria" no lugar da soma dele. A API já manda nessa ordem; ordenar de novo
 * custa pouco e não depende disso. Pago e previsto ficam em sequência na mesma barra, na escala da maior soma.
 */
export function barrasDasCategorias(gastos: GastoDaCategoria[]): BarraDaCategoria[] {
  const comTotal = gastos.map((gasto) => ({
    ...gasto,
    total: somar([gasto.pago, gasto.previsto]),
  }));
  comTotal.sort((a, b) => Number(b.total) - Number(a.total));
  const topo = topoDaEscala(comTotal.map(({ total }) => Number(total)));
  return comTotal.map(({ categoria, pago, previsto, total }) => {
    const negativo = ehNegativo(total);
    // Com o total positivo, uma das partes ainda pode ser negativa: ela não desenha nada
    const desenha = !negativo && topo !== null;
    return {
      chave: categoria?.id ?? SEM_CATEGORIA,
      nome: categoria?.nome ?? 'Sem categoria',
      categoria: categoria?.nome ?? null,
      pago,
      previsto,
      total,
      negativo,
      fracaoPago: desenha ? fracao(Number(pago), topo) : 0,
      fracaoPrevisto: desenha ? fracao(Number(previsto), topo) : 0,
    };
  });
}

/** Lançamentos do mês, só as despesas da categoria. O mês vai na URL para o link funcionar também em outra aba. */
export function linkDaCategoria(mes: Mes, chave: string): string {
  return `/lancamentos?${new URLSearchParams({ mes, tipo: 'DESPESA', categoria: chave })}`;
}

export type PontoDoAno = { indice: number; x: number; y: number };

export type LinhasDoAno = {
  topo: number;
  /** O último mês com dado, de 0 (janeiro) a 11. */
  ultimoIndice: number;
  pontos: Record<Serie, PontoDoAno[]>;
};

/** Centro da coluna do mês, de 0 a 100: as colunas dos nomes dos meses ficam alinhadas com os pontos. */
export function xDoMes(indice: number): number {
  return ((indice + 0.5) / 12) * 100;
}

/**
 * Um ponto por mês com dado, em porcentagem do gráfico (y = 0 é o topo). Mês futuro é nulo e não vira ponto: a linha
 * para no último mês com dado. Null quando não há nada positivo no ano.
 */
export function linhasDoAno(meses: MesDoAno[]): LinhasDoAno | null {
  const topo = topoDaEscala(
    meses.flatMap((item) =>
      SERIES.map((serie) => (item[serie] === null ? null : Number(item[serie]))),
    ),
    { arredondar: true },
  );
  if (topo === null) return null;
  const pontos = {} as Record<Serie, PontoDoAno[]>;
  let ultimoIndice = -1;
  for (const serie of SERIES) {
    pontos[serie] = [];
    meses.forEach((item, indice) => {
      const valor = item[serie];
      if (valor === null) return;
      ultimoIndice = Math.max(ultimoIndice, indice);
      pontos[serie].push({ indice, x: xDoMes(indice), y: (1 - fracao(Number(valor), topo)) * 100 });
    });
  }
  return { topo, ultimoIndice, pontos };
}

/** Os pontos ligados no `points` do SVG. */
export function pontosDaLinha(pontos: PontoDoAno[]): string {
  return pontos.map(({ x, y }) => `${x},${y}`).join(' ');
}
