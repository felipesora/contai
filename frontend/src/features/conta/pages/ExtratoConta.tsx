import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ApiError } from '@/api/client';
import { Alerta } from '@/components/ui/Alerta';
import { Card } from '@/components/ui/Card';
import { Carregando } from '@/components/ui/Carregando';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinhaDeLista } from '@/components/ui/LinhaDeLista';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import type { Conta } from '@/api/contas';
import type { Lancamento } from '@/features/conta/api/contas';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { ComConta } from '@/features/conta/components/ComConta';
import { IconeDoLancamento } from '@/features/conta/components/IconeDoLancamento';
import { ListaPorDia } from '@/components/ui/ListaPorDia';
import { DialogosDaMovimentacao } from '@/features/conta/components/DialogosDaMovimentacao';
import { DialogoExcluirLancamento } from '@/features/conta/components/DialogoExcluirLancamento';
import { IconeEditar, IconeExcluir } from '@/components/ui/Icones';
import { SkeletonDeLista } from '@/components/ui/Skeleton';
import { Valor } from '@/components/ui/Valor';
import {
  useArquivarConta,
  useDesarquivarConta,
  useExcluirConta,
  useExtrato,
} from '@/features/conta/hooks/useContasEscrita';
import { ACAO_DA_LINHA, LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';
import {
  ROTULOS_TIPO_CONTA,
  AVISO_EXCLUIR_PAGAMENTO,
  explicacaoDoSaldoAtual,
  explicacaoDoSaldoInicial,
  movimentacaoDoExtrato,
  naturezaDaTransferencia,
  ordenarExtrato,
  podeEditar,
  tipoNaLinhaDeBaixo,
  tituloDoLancamento,
} from '@/features/conta/lib/regrasConta';
import { useAviso } from '@/hooks/useAviso';
import { useDialogoDaLista } from '@/hooks/useDialogoDaLista';
import { useMes } from '@/hooks/useMes';
import { mensagemErro } from '@/lib/errosApi';
import { formatarData } from '@/lib/formatadores';
import { formatarMes, type Mes } from '@/lib/mes';
import { tomDoTipo } from '@/lib/tomDoValor';

export function ExtratoConta() {
  const { contaId = '' } = useParams();
  // A navegação do router roda numa transição: enquanto a tela de Contas carrega, esta continua
  // montada e, com a lista recarregada sem a conta, mostraria "Conta não encontrada".
  const [saindo, setSaindo] = useState(false);
  // Fica fora do Extrato: ao desarquivar, a conta passa da lista de arquivadas para a de ativas.
  const [desarquivada, setDesarquivada] = useState<string | null>(null);
  if (saindo) return <Carregando texto="Voltando para as contas…" />;
  return (
    <section className="space-y-6">
      <ComConta contaId={contaId} incluirArquivadas>
        {(conta) => (
          <Extrato
            conta={conta}
            aoSair={() => setSaindo(true)}
            acabouDeDesarquivar={desarquivada === conta.id}
            aoDesarquivar={() => setDesarquivada(conta.id)}
          />
        )}
      </ComConta>
    </section>
  );
}

type PropsExtrato = {
  conta: Conta;
  aoSair: () => void;
  acabouDeDesarquivar: boolean;
  aoDesarquivar: () => void;
};

function Extrato({ conta, aoSair, acabouDeDesarquivar, aoDesarquivar }: PropsExtrato) {
  // Conta arquivada fica só para consulta: o backend recusa qualquer mudança nela.
  const somenteConsulta = conta.arquivada;
  const { mes } = useMes();
  const extrato = useExtrato(conta.id, mes);
  const [dialogoConta, setDialogoConta] = useState<'excluir' | 'arquivar' | null>(null);
  const { dialogo, abrir, fechar, concluir, tituloDaLista } = useDialogoDaLista<{
    acao: 'editar' | 'excluir';
    lancamento: Lancamento;
  }>();
  const movimentacao = dialogo && movimentacaoDoExtrato(dialogo.lancamento, conta);
  // Editar o resto é em outra tela
  const aExcluir = dialogo && !movimentacao ? dialogo.lancamento : null;

  // O saldo inicial fica no fim e fora dos dias: ele pode ser mais novo que o lançamento logo acima
  const linhas = ordenarExtrato(extrato.data ?? []);
  const lancamentos = linhas.filter((l) => l.tipo !== 'SALDO_INICIAL');
  const saldoInicial = linhas.filter((l) => l.tipo === 'SALDO_INICIAL');
  const linha = (lancamento: Lancamento) => (
    <LinhaDoExtrato
      key={lancamento.id}
      conta={conta}
      mes={mes}
      lancamento={lancamento}
      comAcoes={!somenteConsulta}
      aoEditar={() => abrir({ acao: 'editar', lancamento })}
      aoExcluir={() => abrir({ acao: 'excluir', lancamento })}
    />
  );

  return (
    <>
      <CabecalhoTela
        comMes
        titulo={conta.nome}
        subtitulo={[ROTULOS_TIPO_CONTA[conta.tipo], conta.instituicao].filter(Boolean).join(' · ')}
        voltarPara="/contas"
        acoes={
          somenteConsulta ? (
            <BotaoDesarquivar conta={conta} aoDesarquivar={aoDesarquivar} />
          ) : (
            <>
              <Link to={`/contas/${conta.id}/lancamentos/novo`} className={LINK_PRIMARIO}>
                Novo lançamento
              </Link>
              <Link to={`/contas/${conta.id}/transferencias/nova`} className={LINK_SECUNDARIO}>
                Transferir
              </Link>
              <Link to={`/contas/${conta.id}/editar`} className={LINK_SECUNDARIO}>
                Editar
              </Link>
              <button
                type="button"
                className={LINK_SECUNDARIO}
                onClick={() => setDialogoConta('arquivar')}
              >
                Arquivar
              </button>
              <button
                type="button"
                className={LINK_SECUNDARIO}
                onClick={() => setDialogoConta('excluir')}
              >
                Excluir
              </button>
            </>
          )
        }
      />

      {somenteConsulta && (
        <p role="note" className="rounded-campo bg-fundo p-3 text-sm text-texto-suave">
          Conta arquivada: só para consulta. Ela não entra no saldo disponível e não recebe
          lançamentos. Desarquive para voltar a usá-la.
        </p>
      )}

      {acabouDeDesarquivar && (
        <p role="status" className="rounded-campo bg-sucesso-fundo p-3 text-sm text-sucesso">
          Conta desarquivada. Pode ter havido movimento enquanto ela estava arquivada:{' '}
          <LinkTexto to={`/contas/${conta.id}/saldo-hoje`}>confira o saldo de hoje</LinkTexto>.
        </p>
      )}

      <Card className="flex flex-wrap items-end justify-between gap-4 p-5">
        <div>
          <p className="text-sm text-texto-suave">Saldo atual</p>
          <p className="text-3xl font-bold" data-testid="saldo-atual">
            <Valor valor={conta.saldoAtual} />
          </p>
          <p className="mt-1 text-sm text-texto-suave" data-testid="explicacao-saldo">
            {explicacaoDoSaldoAtual(conta)}
          </p>
        </div>
        {!somenteConsulta && (
          <Link to={`/contas/${conta.id}/saldo-hoje`} className={LINK_SECUNDARIO}>
            Corrigir saldo de hoje
          </Link>
        )}
      </Card>

      <div className="space-y-3">
        <h2
          ref={tituloDaLista}
          tabIndex={-1}
          className="text-lg font-semibold first-letter:uppercase"
        >
          Extrato de {formatarMes(mes)}
        </h2>

        {extrato.isPending && <SkeletonDeLista texto="Carregando extrato…" />}

        {extrato.isError && (
          <ErroAoCarregar
            mensagem={`Não foi possível carregar o extrato: ${mensagemErro(extrato.error)}`}
            aoTentarDeNovo={() => extrato.refetch()}
          />
        )}

        {extrato.isSuccess && extrato.data.length === 0 && (
          <Vazio>Nenhum lançamento em {formatarMes(mes)}.</Vazio>
        )}

        {extrato.isSuccess && extrato.data.length > 0 && (
          <div role="group" aria-label="Lançamentos do mês" className="space-y-5">
            <ListaPorDia itens={lancamentos} dataDe={(lancamento) => lancamento.data}>
              {linha}
            </ListaPorDia>
            {saldoInicial.length > 0 && (
              <Card como="ul" aria-label="Saldo inicial">
                {saldoInicial.map(linha)}
              </Card>
            )}
          </div>
        )}
      </div>

      {dialogoConta && (
        <DialogosDaConta
          conta={conta}
          dialogo={dialogoConta}
          aoSair={aoSair}
          aoTrocar={setDialogoConta}
          aoFechar={() => setDialogoConta(null)}
        />
      )}
      {dialogo && movimentacao && (
        <DialogosDaMovimentacao
          acao={dialogo.acao}
          produtoId={dialogo.lancamento.produtoId!}
          movimentacao={movimentacao}
          aoFechar={fechar}
          aoConcluir={concluir}
        />
      )}
      {aExcluir && (
        <DialogoExcluirLancamento
          titulo={tituloDoLancamento(aExcluir)}
          valor={aExcluir.valor}
          data={aExcluir.data}
          exclusao={
            aExcluir.tipo === 'TRANSFERENCIA'
              ? {
                  tipo: 'transferencia',
                  transferenciaId: aExcluir.transferenciaId!,
                  aviso: `A transferência sai das duas contas: desta e de ${
                    aExcluir.outraConta?.nome ?? 'outra conta'
                  }.`,
                }
              : {
                  tipo: 'lancamento',
                  lancamentoId: aExcluir.id,
                  aviso: aExcluir.tipo === 'PAGAMENTO_FATURA' ? AVISO_EXCLUIR_PAGAMENTO : undefined,
                }
          }
          aoFechar={fechar}
          aoExcluir={concluir}
        />
      )}
    </>
  );
}

type PropsLinha = {
  conta: Conta;
  mes: Mes;
  lancamento: Lancamento;
  comAcoes: boolean;
  /** Só aplicação e resgate: o resto se edita em outra tela. */
  aoEditar: () => void;
  aoExcluir: () => void;
};

function LinhaDoExtrato({ conta, mes, lancamento, comAcoes, aoEditar, aoExcluir }: PropsLinha) {
  const titulo = tituloDoLancamento(lancamento);
  const editarEm =
    lancamento.tipo === 'TRANSFERENCIA'
      ? `/contas/${conta.id}/transferencias/${lancamento.transferenciaId}/editar?mes=${mes}`
      : `/contas/${conta.id}/lancamentos/${lancamento.id}/editar?mes=${mes}`;

  const saldoInicial = lancamento.tipo === 'SALDO_INICIAL';

  return (
    <LinhaDeLista
      icone={
        <IconeDoLancamento
          tipo={lancamento.tipo}
          investimento={naturezaDaTransferencia(lancamento) !== null}
          categoria={lancamento.categoria}
        />
      }
      titulo={titulo}
      detalhe={
        saldoInicial ? (
          // Fica fora dos dias, então a data vem na linha. O título já diz o tipo
          <>
            <p>{formatarData(lancamento.data)}</p>
            {explicacaoDoSaldoInicial(lancamento.valor, conta).map((texto) => (
              <p key={texto} className="mt-1">
                {texto}
              </p>
            ))}
          </>
        ) : (
          [
            tipoNaLinhaDeBaixo(lancamento),
            // Sem descrição, a categoria já é o título
            lancamento.descricao !== null && nomeDaCategoria(lancamento),
          ]
            .filter(Boolean)
            .join(' · ')
        )
      }
      valor={
        // Com sinal, menos o saldo inicial; a transferência mostra para que lado o dinheiro foi
        <Valor valor={lancamento.valor} tom={tomDoTipo(lancamento.tipo)} comSinal={!saldoInicial} />
      }
      // O saldo inicial é calculado: não se edita nem exclui. Ações sempre visíveis, para o celular.
      acoes={
        comAcoes &&
        !saldoInicial && (
          <>
            {movimentacaoDoExtrato(lancamento, conta) ? (
              <button
                type="button"
                aria-label={`Editar ${titulo}`}
                className={ACAO_DA_LINHA}
                onClick={aoEditar}
              >
                <IconeEditar />
              </button>
            ) : podeEditar(lancamento) ? (
              <Link to={editarEm} aria-label={`Editar ${titulo}`} className={ACAO_DA_LINHA}>
                <IconeEditar />
              </Link>
            ) : null}
            <button
              type="button"
              aria-label={`Excluir ${titulo}`}
              className={`${ACAO_DA_LINHA} hover:text-erro`}
              onClick={aoExcluir}
            >
              <IconeExcluir />
            </button>
          </>
        )
      }
    />
  );
}

/** Só receita e despesa têm categoria; transferência e saldo inicial ficam sem nada aqui. */
function nomeDaCategoria(lancamento: Lancamento) {
  if (lancamento.tipo !== 'RECEITA' && lancamento.tipo !== 'DESPESA') return null;
  return lancamento.categoria?.nome ?? 'Sem categoria';
}

type PropsDialogosDaConta = {
  conta: Conta;
  dialogo: 'excluir' | 'arquivar';
  aoSair: () => void;
  aoTrocar: (dialogo: 'excluir' | 'arquivar') => void;
  aoFechar: () => void;
};

/**
 * Excluir só funciona sem lançamentos além do saldo inicial e sem cartão ou recorrência que use a conta. Fora isso a
 * API responde 422, e o diálogo troca para o de arquivar, com o motivo que veio dela.
 */
function DialogosDaConta({ conta, dialogo, aoSair, aoTrocar, aoFechar }: PropsDialogosDaConta) {
  const navigate = useNavigate();
  const avisar = useAviso();
  // Roda antes de a lista recarregar sem a conta (ver useEscrita)
  const sair = () => {
    aoSair();
    navigate('/contas', { replace: true });
  };
  const excluir = useExcluirConta(conta.id, () => {
    avisar(`Conta ${conta.nome} excluída.`);
    sair();
  });
  const arquivar = useArquivarConta(conta.id, () => {
    avisar(`Conta ${conta.nome} arquivada.`);
    sair();
  });
  const [motivoDaRecusa, setMotivoDaRecusa] = useState<string | null>(null);

  if (dialogo === 'excluir') {
    return (
      <DialogoConfirmacao
        titulo="Excluir conta"
        textoConfirmar="Excluir conta"
        perigo
        confirmando={excluir.isPending}
        erro={excluir.isError ? mensagemErro(excluir.error) : undefined}
        aoConfirmar={() =>
          excluir.mutate(undefined, {
            onError: (erro) => {
              if (erro instanceof ApiError && erro.status === 422) {
                excluir.reset();
                setMotivoDaRecusa(mensagemErro(erro));
                aoTrocar('arquivar');
              }
            },
          })
        }
        aoCancelar={aoFechar}
      >
        A conta {conta.nome} será excluída. Só dá para excluir uma conta sem lançamentos e que não é
        usada por cartão ou recorrência. Se ela já foi usada, arquive.
      </DialogoConfirmacao>
    );
  }

  return (
    <DialogoConfirmacao
      titulo="Arquivar conta"
      textoConfirmar="Arquivar conta"
      perigo
      confirmando={arquivar.isPending}
      erro={arquivar.isError ? mensagemErro(arquivar.error) : undefined}
      aoConfirmar={() => arquivar.mutate(undefined)}
      aoCancelar={aoFechar}
    >
      {motivoDaRecusa && <p className="mb-2">{motivoDaRecusa}</p>}
      <p>
        Ao arquivar, a conta sai da lista de contas e do saldo disponível, e os lançamentos dela não
        poderão mais ser alterados. Ela fica em Contas › Contas arquivadas, onde dá para consultar e
        desarquivar.
      </p>
    </DialogoConfirmacao>
  );
}

function BotaoDesarquivar({ conta, aoDesarquivar }: { conta: Conta; aoDesarquivar: () => void }) {
  const desarquivar = useDesarquivarConta(conta, aoDesarquivar);
  return (
    <div className="flex flex-col items-end gap-2">
      <button
        type="button"
        className={LINK_PRIMARIO}
        disabled={desarquivar.isPending}
        onClick={() => desarquivar.mutate()}
      >
        {desarquivar.isPending ? 'Desarquivando…' : 'Desarquivar'}
      </button>
      {desarquivar.isError && <Alerta tipo="erro">{mensagemErro(desarquivar.error)}</Alerta>}
    </div>
  );
}
