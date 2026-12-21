import type { ReactNode } from 'react';
import { Card } from '@/components/ui/Card';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { Valor } from '@/components/ui/Valor';
import type { Saldos } from '@/features/painel/api/painel';
import { useSaldos } from '@/features/painel/hooks/usePainel';
import { ultimoDiaDoMes } from '@/features/painel/lib/vencimentos';
import { useMes } from '@/hooks/useMes';
import { mensagemErro } from '@/lib/errosApi';
import { formatarData } from '@/lib/formatadores';
import type { Mes } from '@/lib/mes';

/**
 * Só o saldo previsto segue o mês do topo. Saldo atual e total investido são sempre de hoje, e o texto de cada card
 * diz isso: sem ele, trocar o mês e ver o mesmo número parece erro.
 */
export function CardsDeSaldo() {
  const { mes } = useMes();
  const saldos = useSaldos(mes);

  if (saldos.isPending) return <Carregando texto="Carregando saldos…" />;
  if (saldos.isError) {
    return (
      <ErroAoCarregar
        mensagem={`Não foi possível carregar os saldos: ${mensagemErro(saldos.error)}`}
        aoTentarDeNovo={() => saldos.refetch()}
      />
    );
  }

  const { saldoAtual, totalInvestido } = saldos.data;
  return (
    <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
      <CardDeSaldo titulo="Saldo atual" detalhe="Hoje, sem contar investimentos">
        <Valor valor={saldoAtual} />
      </CardDeSaldo>
      {/* O de outro mês não serve nem por um instante: espera o do mês novo */}
      {saldos.isPlaceholderData ? (
        <CardDeSaldo titulo="Saldo previsto" detalhe={`Em ${formatarData(ultimoDiaDoMes(mes))}`}>
          <span className="text-base font-normal text-texto-suave">Carregando…</span>
        </CardDeSaldo>
      ) : (
        <CardPrevisto mes={mes} previsto={saldos.data.previsto} />
      )}
      <CardDeSaldo
        titulo="Total investido"
        detalhe="Tudo o que está nas contas de investimento hoje, sem rendimentos"
      >
        <Valor valor={totalInvestido} />
      </CardDeSaldo>
    </div>
  );
}

/** Em mês passado não existe previsto: o card some. */
function CardPrevisto({ mes, previsto }: { mes: Mes; previsto: Saldos['previsto'] }) {
  if (!previsto) return null;
  return (
    <CardDeSaldo
      titulo="Saldo previsto"
      detalhe={`Em ${formatarData(ultimoDiaDoMes(mes))}`}
      rodape={
        <dl className="space-y-1 text-sm">
          <Parcela rotulo="Receitas a receber" valor={previsto.receitas} />
          <Parcela rotulo="Despesas a pagar" valor={previsto.despesas} />
          <Parcela rotulo="Faturas a pagar" valor={previsto.faturas} />
        </dl>
      }
    >
      <Valor valor={previsto.saldo} />
    </CardDeSaldo>
  );
}

function Parcela({ rotulo, valor }: { rotulo: string; valor: string }) {
  return (
    <div className="flex justify-between gap-2">
      <dt className="text-texto-suave">{rotulo}</dt>
      <dd>
        <Valor valor={valor} neutro />
      </dd>
    </div>
  );
}

type PropsCard = { titulo: string; detalhe: string; children: ReactNode; rodape?: ReactNode };

function CardDeSaldo({ titulo, detalhe, children, rodape }: PropsCard) {
  return (
    <Card como="section" aria-label={titulo} className="space-y-1 p-4">
      <h2 className="text-sm font-semibold text-texto-suave">{titulo}</h2>
      <p className="text-2xl font-bold">{children}</p>
      <p className="text-sm text-texto-suave">{detalhe}</p>
      {rodape && <div className="border-t border-borda pt-2">{rodape}</div>}
    </Card>
  );
}
