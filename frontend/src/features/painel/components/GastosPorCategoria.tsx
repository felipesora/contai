import { useState } from 'react';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Valor } from '@/components/ui/Valor';
import { Vazio } from '@/components/ui/Vazio';
import { Grafico } from '@/features/painel/components/Grafico';
import { useGastosPorCategoria } from '@/features/painel/hooks/usePainel';
import {
  barrasDasCategorias,
  CATEGORIAS_VISIVEIS,
  linkDaCategoria,
  type BarraDaCategoria,
} from '@/features/painel/lib/graficos';
import { useMes } from '@/hooks/useMes';
import { mensagemErro } from '@/lib/errosApi';
import { formatarMoeda } from '@/lib/formatadores';
import { formatarMes, type Mes } from '@/lib/mes';

/**
 * Uma barra deitada por categoria de despesa, com o pago e, em seguida, o previsto. É o único gráfico com o que ainda
 * não aconteceu, e a nota do título diz isso.
 */
export function GastosPorCategoria() {
  const { mes } = useMes();
  const gastos = useGastosPorCategoria(mes);
  // Volta às 8 maiores ao trocar de mês
  const [todasDoMes, setTodasDoMes] = useState<Mes | null>(null);
  const todas = todasDoMes === mes;

  const barras = gastos.isSuccess ? barrasDasCategorias(gastos.data) : [];
  const sobra = barras.length - CATEGORIAS_VISIVEIS;

  return (
    <Grafico
      id="titulo-gastos-por-categoria"
      titulo="Gastos por categoria"
      nota="O que já foi pago e o que ainda está previsto no mês"
      acao={barras.length > 0 && <Legenda />}
    >
      {gastos.isPending ? (
        <Carregando texto="Carregando gastos por categoria…" />
      ) : gastos.isError ? (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar os gastos por categoria: ${mensagemErro(gastos.error)}`}
          aoTentarDeNovo={() => gastos.refetch()}
        />
      ) : barras.length === 0 ? (
        <Vazio>Nenhum gasto pago ou previsto em {formatarMes(mes)}.</Vazio>
      ) : (
        <>
          <ul aria-label="Gastos por categoria" className="space-y-3">
            {(todas ? barras : barras.slice(0, CATEGORIAS_VISIVEIS)).map((barra) => (
              <Linha key={barra.chave} barra={barra} mes={mes} />
            ))}
          </ul>
          {sobra > 0 && (
            <button
              type="button"
              aria-expanded={todas}
              className="text-sm font-semibold text-marca underline decoration-marca/30 underline-offset-4 hover:text-texto hover:decoration-current"
              onClick={() => setTodasDoMes(todas ? null : mes)}
            >
              {todas ? 'Ver só as 8 maiores' : `Ver todas (mais ${sobra})`}
            </button>
          )}
        </>
      )}
    </Grafico>
  );
}

function Legenda() {
  return (
    <div aria-hidden="true" className="flex gap-4 text-sm text-texto-suave">
      <span className="flex items-center gap-1.5">
        <span className="inline-block h-3 w-4 rounded-sm bg-despesas" />
        Pago
      </span>
      <span className="flex items-center gap-1.5">
        <span className="inline-block h-3 w-4 rounded-sm border border-despesas bg-despesas-previsto" />
        Previsto
      </span>
    </div>
  );
}

/**
 * Nome, barra e total. O leitor de tela ouve o nome (o link) e depois o pago, o previsto e o total, em texto; a barra
 * é só para os olhos.
 */
function Linha({ barra, mes }: { barra: BarraDaCategoria; mes: Mes }) {
  return (
    <li className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-x-3 gap-y-1 sm:grid-cols-[10rem_minmax(0,1fr)_auto]">
      <LinkTexto
        to={linkDaCategoria(mes, barra.chave)}
        className="min-w-0 truncate text-sm"
        title={barra.nome}
      >
        {barra.nome}
      </LinkTexto>
      <div
        aria-hidden="true"
        className="col-span-2 row-start-2 flex h-4 gap-0.5 sm:col-span-1 sm:col-start-2 sm:row-start-1"
        title={`Pago ${formatarMoeda(barra.pago)} · previsto ${formatarMoeda(barra.previsto)}`}
      >
        {barra.fracaoPago > 0 && (
          <div className="rounded-sm bg-despesas" style={{ width: `${barra.fracaoPago * 100}%` }} />
        )}
        {barra.fracaoPrevisto > 0 && (
          <div
            className="rounded-sm border border-despesas bg-despesas-previsto"
            style={{ width: `${barra.fracaoPrevisto * 100}%` }}
          />
        )}
      </div>
      <span className="text-right text-sm font-semibold tabular-nums sm:col-start-3 sm:row-start-1">
        <span className="sr-only">
          Pago <Valor valor={barra.pago} neutro />, previsto <Valor valor={barra.previsto} neutro />
          , total{' '}
        </span>
        <Valor valor={barra.total} neutro />
      </span>
    </li>
  );
}
