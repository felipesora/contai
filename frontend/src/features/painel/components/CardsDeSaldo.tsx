import type { ReactNode } from 'react';
import { Card } from '@/components/ui/Card';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Rendimento } from '@/components/ui/Rendimento';
import { Skeleton } from '@/components/ui/Skeleton';
import { Valor } from '@/components/ui/Valor';
import type { Saldos } from '@/features/painel/api/painel';
import { AreaCarregando, EsqueletoDosSaldos } from '@/features/painel/components/Esqueletos';
import { useSaldos } from '@/features/painel/hooks/usePainel';
import { gradeDosSaldos } from '@/features/painel/lib/grades';
import { temPrevisto, ultimoDiaDoMes } from '@/features/painel/lib/vencimentos';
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

  if (saldos.isPending) {
    return (
      <AreaCarregando texto="Carregando saldos…">
        <EsqueletoDosSaldos comPrevisto={temPrevisto(mes)} />
      </AreaCarregando>
    );
  }
  if (saldos.isError) {
    return (
      <ErroAoCarregar
        mensagem={`Não foi possível carregar os saldos: ${mensagemErro(saldos.error)}`}
        aoTentarDeNovo={() => saldos.refetch()}
      />
    );
  }

  const { saldoAtual } = saldos.data;
  // Enquanto o mês novo não chega, o previsto na mão é o de outro mês: vale o que se espera do mês novo
  const comPrevisto = saldos.isPlaceholderData ? temPrevisto(mes) : saldos.data.previsto !== null;
  return (
    <div className={gradeDosSaldos(comPrevisto)}>
      <CardSaldoAtual
        saldo={saldoAtual}
        className={comPrevisto ? 'sm:col-span-2 xl:col-span-1' : ''}
      />
      {/* O de outro mês não serve nem por um instante: espera o do mês novo */}
      {saldos.isPlaceholderData ? (
        comPrevisto && (
          <CardDeSaldo titulo="Saldo previsto" detalhe={`Em ${formatarData(ultimoDiaDoMes(mes))}`}>
            <AreaCarregando texto="Carregando saldo previsto…">
              <Skeleton className="my-1 h-7 w-32" />
            </AreaCarregando>
          </CardDeSaldo>
        )
      ) : (
        <CardPrevisto mes={mes} previsto={saldos.data.previsto} />
      )}
      <CardInvestido saldos={saldos.data} />
    </div>
  );
}

/**
 * O card em destaque, petróleo nos dois temas. Nele o vermelho do saldo negativo é mais claro: o dos outros cards some
 * no fundo. A troca é na variável, e não na classe, para o `Valor` seguir decidindo quando usar o vermelho.
 */
function CardSaldoAtual({ saldo, className }: { saldo: string; className: string }) {
  return (
    <section
      aria-label="Saldo atual"
      className={`flex flex-col justify-between gap-4 rounded-card bg-petroleo p-5 text-white shadow-(--sombra-card) [--color-erro:var(--color-erro-no-petroleo)] sm:p-6 ${className}`}
    >
      <div>
        <h2 className="text-sm font-medium text-marca-clara">Saldo atual</h2>
        <p className="text-4xl leading-tight font-bold tracking-tight break-words">
          <Valor valor={saldo} />
        </p>
      </div>
      <p className="text-sm text-marca-clara">Hoje, sem contar investimentos</p>
    </section>
  );
}

/** O mesmo total da tela Investimentos. O rendimento não entra em nenhum outro número do painel (ADR 0030). */
function CardInvestido({
  saldos: { totalInvestido, rendimentoInvestido, temInvestimentos },
}: {
  saldos: Saldos;
}) {
  return (
    <CardDeSaldo
      titulo="Total investido"
      detalhe={
        temInvestimentos
          ? 'Hoje, pelo valor atual dos produtos'
          : 'Você não tem investimentos ativos'
      }
      link={
        temInvestimentos ? (
          <LinkTexto to="/investimentos">Ver investimentos</LinkTexto>
        ) : (
          <LinkTexto to="/investimentos/novo">Cadastrar investimento</LinkTexto>
        )
      }
    >
      <Valor valor={totalInvestido} />
      {rendimentoInvestido !== null && (
        <p className="text-sm font-normal tracking-normal">
          <Rendimento rendimento={rendimentoInvestido} rendimentoPercentual={null} semValor="" />{' '}
          <span className="text-texto-suave">de rendimento</span>
        </p>
      )}
    </CardDeSaldo>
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
      <dd className="shrink-0 whitespace-nowrap">
        <Valor valor={valor} neutro />
      </dd>
    </div>
  );
}

type PropsCard = {
  titulo: string;
  detalhe: string;
  children: ReactNode;
  rodape?: ReactNode;
  link?: ReactNode;
};

function CardDeSaldo({ titulo, detalhe, children, rodape, link }: PropsCard) {
  return (
    <Card como="section" aria-label={titulo} className="min-w-0 space-y-1 p-5">
      <h2 className="text-sm font-medium text-texto-suave">{titulo}</h2>
      <div className="text-2xl font-bold tracking-tight break-words">{children}</div>
      <p className="text-sm text-texto-suave">{detalhe}</p>
      {rodape && <div className="mt-2 border-t border-borda pt-2">{rodape}</div>}
      {link && <p className="pt-1 text-sm">{link}</p>}
    </Card>
  );
}
