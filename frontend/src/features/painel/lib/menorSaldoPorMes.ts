import type { OpcaoDePagamento } from '@/features/painel/api/possoComprar';
import { fracao, topoDaEscala } from '@/features/painel/lib/graficos';
import { ehNegativo, type ValorApi } from '@/lib/dinheiro';
import type { Mes } from '@/lib/mes';

export type BarraDoMenorSaldo = {
  mes: Mes;
  /** O dia do mês em que o saldo fica menor. */
  dia: number;
  valor: ValorApi;
  negativo: boolean;
  /** Se é o menor saldo da opção. Nenhuma barra é, quando ele cai depois do último mês do gráfico. */
  menor: boolean;
  fracao: number;
};

/** Uma barra por mês, na mesma escala, a partir de zero. O `number` é só para o desenho, como nos outros gráficos. */
export function barrasDoMenorSaldo({
  meses,
  dataDoMenorSaldo,
}: Pick<OpcaoDePagamento, 'meses' | 'dataDoMenorSaldo'>): BarraDoMenorSaldo[] {
  const tamanhos = meses.map(({ menorSaldo }) => Math.abs(Number(menorSaldo)));
  const topo = topoDaEscala(tamanhos);
  return meses.map(({ mes, menorSaldo, data }, i) => ({
    mes,
    dia: Number(data.slice(8)),
    valor: menorSaldo,
    negativo: ehNegativo(menorSaldo),
    menor: data === dataDoMenorSaldo,
    fracao: topo === null ? 0 : fracao(tamanhos[i], topo),
  }));
}
