import { useState } from 'react';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { IconeCategoria } from '@/components/ui/IconeCategoria';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Valor } from '@/components/ui/Valor';
import { Vazio } from '@/components/ui/Vazio';
import { Bloco } from '@/features/painel/components/Bloco';
import { AreaCarregando, EsqueletoDeLinhas } from '@/features/painel/components/Esqueletos';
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
    <Bloco
      id="titulo-gastos-por-categoria"
      titulo="Gastos por categoria"
      nota="O que já foi pago e o que ainda está previsto no mês"
      acao={barras.length > 0 && <Legenda />}
    >
      {gastos.isPending ? (
        <AreaCarregando texto="Carregando gastos por categoria…">
          <EsqueletoDeLinhas />
        </AreaCarregando>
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
              className="min-h-11 text-sm font-semibold text-marca underline decoration-marca/30 underline-offset-4 hover:text-texto hover:decoration-current"
              onClick={() => setTodasDoMes(todas ? null : mes)}
            >
              {todas ? 'Ver só as 8 maiores' : `Ver todas (mais ${sobra})`}
            </button>
          )}
        </>
      )}
    </Bloco>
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
 * Ícone, nome, total e, embaixo, a barra. O leitor de tela ouve o nome (o link) e depois o pago, o previsto e o total,
 * em texto; a barra é só para os olhos. O link cobre a linha toda, para o alvo de toque não ser só o nome.
 */
function Linha({ barra, mes }: { barra: BarraDaCategoria; mes: Mes }) {
  return (
    <li
      className="relative flex min-h-11 items-center gap-3"
      title={`Pago ${formatarMoeda(barra.pago)} · previsto ${formatarMoeda(barra.previsto)}`}
    >
      <IconeCategoria nome={barra.categoria} />
      <div className="min-w-0 flex-1 space-y-1.5">
        <div className="flex items-baseline justify-between gap-3 text-sm">
          <LinkTexto
            to={linkDaCategoria(mes, barra.chave)}
            className="min-w-0 break-words after:absolute after:inset-0"
          >
            {barra.nome}
          </LinkTexto>
          <span className="shrink-0 font-semibold">
            <span className="sr-only">
              Pago <Valor valor={barra.pago} neutro />, previsto{' '}
              <Valor valor={barra.previsto} neutro />, total{' '}
            </span>
            <Valor valor={barra.total} neutro />
          </span>
        </div>
        <div aria-hidden="true" className="flex h-2 gap-0.5 overflow-hidden rounded-full bg-trilho">
          {barra.fracaoPago > 0 && (
            <div className="bg-despesas" style={{ width: `${barra.fracaoPago * 100}%` }} />
          )}
          {barra.fracaoPrevisto > 0 && (
            <div
              className="border border-despesas bg-despesas-previsto"
              style={{ width: `${barra.fracaoPrevisto * 100}%` }}
            />
          )}
        </div>
      </div>
    </li>
  );
}
