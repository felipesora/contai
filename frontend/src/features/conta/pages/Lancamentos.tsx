import { useState } from 'react';
import { Link } from 'react-router-dom';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { IconeEditar, IconeExcluir } from '@/components/ui/Icones';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Valor } from '@/components/ui/Valor';
import { Vazio } from '@/components/ui/Vazio';
import type { LancamentoDoMes } from '@/features/conta/api/contas';
import { DialogoExcluirLancamento } from '@/features/conta/components/DialogoExcluirLancamento';
import { useContas, useLancamentosDoMes } from '@/features/conta/hooks/useContas';
import {
  contasDoItem,
  itemSomenteConsulta,
  tituloDoItemDoMes,
  totaisDoMes,
} from '@/features/conta/lib/regrasConta';
import { estadoDeVolta } from '@/features/conta/lib/voltarPara';
import { useMes } from '@/hooks/useMes';
import { mesDaData } from '@/lib/datas';
import { mensagemErro } from '@/lib/errosApi';
import { formatarData } from '@/lib/formatadores';
import { formatarMes } from '@/lib/mes';

const ACAO_DA_LINHA =
  'inline-flex size-10 items-center justify-center rounded-campo text-texto-suave transition-colors hover:bg-fundo hover:text-texto';

/** Receitas, despesas e transferências do mês de todas as contas, do mais novo para o mais antigo. */
export function Lancamentos() {
  const { mes } = useMes();
  const lancamentos = useLancamentosDoMes(mes);
  // Só para o estado vazio: sem conta ativa, o convite é criar a primeira
  const contas = useContas();
  const [aExcluir, setAExcluir] = useState<LancamentoDoMes | null>(null);

  return (
    <section className="space-y-6">
      <CabecalhoTela
        titulo="Lançamentos"
        subtitulo={<span className="first-letter:uppercase">{formatarMes(mes)}</span>}
      />

      {lancamentos.isPending && <Carregando texto="Carregando lançamentos…" />}

      {lancamentos.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar os lançamentos: ${mensagemErro(lancamentos.error)}`}
          aoTentarDeNovo={() => lancamentos.refetch()}
        />
      )}

      {lancamentos.isSuccess && lancamentos.data.length === 0 && (
        <Vazio>
          {contas.isSuccess && contas.data.length === 0 ? (
            <>
              <p>Você ainda não tem contas. Crie uma para começar a lançar.</p>
              <LinkTexto to="/contas/nova" className="mt-2 inline-block">
                Criar a primeira conta
              </LinkTexto>
            </>
          ) : (
            <p>Nenhum lançamento em {formatarMes(mes)}.</p>
          )}
        </Vazio>
      )}

      {lancamentos.isSuccess && lancamentos.data.length > 0 && (
        <>
          <Totais itens={lancamentos.data} />
          <ul
            aria-label="Lançamentos do mês"
            className="divide-y divide-borda rounded-2xl border border-borda bg-superficie"
          >
            {lancamentos.data.map((item) => (
              <Linha key={item.id} item={item} aoExcluir={() => setAExcluir(item)} />
            ))}
          </ul>
        </>
      )}

      {aExcluir && (
        <DialogoExcluirLancamento
          titulo={tituloDoItemDoMes(aExcluir)}
          valor={aExcluir.valor}
          data={aExcluir.data}
          exclusao={
            aExcluir.tipo === 'TRANSFERENCIA'
              ? {
                  tipo: 'transferencia',
                  transferenciaId: aExcluir.transferenciaId!,
                  aviso: `A transferência sai das duas contas: ${aExcluir.conta.nome} e ${
                    aExcluir.contaDestino?.nome ?? 'a outra conta'
                  }.`,
                }
              : { tipo: 'lancamento', lancamentoId: aExcluir.id }
          }
          aoFechar={() => setAExcluir(null)}
        />
      )}
    </section>
  );
}

/** Transferência e investimento não entram: não são ganho nem gasto (ver totaisDoMes). */
function Totais({ itens }: { itens: LancamentoDoMes[] }) {
  const { receitas, despesas, diferenca } = totaisDoMes(itens);
  return (
    <dl className="grid gap-4 rounded-2xl border border-borda bg-superficie p-5 sm:grid-cols-3">
      <div>
        <dt className="text-sm text-texto-suave">Receitas</dt>
        <dd className="text-xl font-bold" data-testid="total-receitas">
          <Valor valor={receitas} />
        </dd>
      </div>
      <div>
        <dt className="text-sm text-texto-suave">Despesas</dt>
        <dd className="text-xl font-bold" data-testid="total-despesas">
          <Valor valor={despesas} />
        </dd>
      </div>
      <div>
        <dt className="text-sm text-texto-suave">Diferença</dt>
        <dd className="text-xl font-bold" data-testid="total-diferenca">
          <Valor valor={diferenca} />
        </dd>
      </div>
    </dl>
  );
}

function Linha({ item, aoExcluir }: { item: LancamentoDoMes; aoExcluir: () => void }) {
  const titulo = tituloDoItemDoMes(item);
  const ehTransferencia = item.tipo === 'TRANSFERENCIA';
  const somenteConsulta = itemSomenteConsulta(item);
  // A edição busca o item no extrato do mês da data; a transferência, no extrato da conta de origem
  const mesDoItem = mesDaData(item.data);
  const editarEm = ehTransferencia
    ? `/contas/${item.conta.id}/transferencias/${item.transferenciaId}/editar?mes=${mesDoItem}`
    : `/contas/${item.conta.id}/lancamentos/${item.id}/editar?mes=${mesDoItem}`;
  const categoria = ehTransferencia ? null : (item.categoria?.nome ?? 'Sem categoria');

  return (
    <li className="flex items-center justify-between gap-3 p-4">
      <div className="min-w-0 flex-1">
        <p className="flex flex-wrap items-center gap-2 font-medium">
          <span>{titulo}</span>
          {somenteConsulta && (
            <span className="rounded-full bg-fundo px-2.5 py-0.5 text-xs font-semibold text-texto-suave">
              Arquivada
            </span>
          )}
        </p>
        <p className="text-sm text-texto-suave">
          {[formatarData(item.data), contasDoItem(item), categoria].filter(Boolean).join(' · ')}
        </p>
      </div>
      {/* A transferência chega positiva: sai sem sinal e sem cor, porque não é ganho nem gasto */}
      <Valor valor={item.valor} className="font-semibold" />
      {!somenteConsulta && (
        <div className="flex shrink-0">
          <Link
            to={editarEm}
            state={estadoDeVolta('lancamentos')}
            aria-label={`Editar ${titulo}`}
            className={ACAO_DA_LINHA}
          >
            <IconeEditar />
          </Link>
          <button
            type="button"
            aria-label={`Excluir ${titulo}`}
            className={`${ACAO_DA_LINHA} hover:text-erro`}
            onClick={aoExcluir}
          >
            <IconeExcluir />
          </button>
        </div>
      )}
    </li>
  );
}
