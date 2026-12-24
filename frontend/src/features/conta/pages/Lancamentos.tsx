import { useEffect, useRef } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router-dom';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Card } from '@/components/ui/Card';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { IconeEditar, IconeExcluir } from '@/components/ui/Icones';
import { LinhaDeLista } from '@/components/ui/LinhaDeLista';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Selo } from '@/components/ui/Selo';
import { SkeletonDeLista } from '@/components/ui/Skeleton';
import { Valor } from '@/components/ui/Valor';
import { Vazio } from '@/components/ui/Vazio';
import type { Categoria } from '@/api/categorias';
import type { CompraPaga } from '@/features/conta/api/comprasPagas';
import type { LancamentoDoMes } from '@/features/conta/api/contas';
import { CategoriaDaLinha } from '@/features/conta/components/CategoriaDaLinha';
import { DialogosDaMovimentacao } from '@/features/conta/components/DialogosDaMovimentacao';
import { DialogoExcluirLancamento } from '@/features/conta/components/DialogoExcluirLancamento';
import { IconeDoLancamento } from '@/features/conta/components/IconeDoLancamento';
import { LinhaDaCompra } from '@/features/conta/components/LinhaDaCompra';
import { FiltrosLancamentos } from '@/features/conta/components/FiltrosLancamentos';
import { useContas } from '@/hooks/useContas';
import { ListaPorDia } from '@/components/ui/ListaPorDia';
import { useComprasPagas, useLancamentosDoMes } from '@/features/conta/hooks/useContasEscrita';
import { filtrarCompras, juntarPorData } from '@/features/conta/lib/comprasPagas';
import {
  AVISO_EXCLUIR_PAGAMENTO,
  contasDoItem,
  podeEditar,
  idDoCampoDeCategoria,
  itemSomenteConsulta,
  pagamentosDeFatura,
  movimentacaoDoItem,
  naturezaDaTransferencia,
  tituloDoItemDoMes,
  totaisDoMes,
} from '@/features/conta/lib/regrasConta';
import { paraCentavos } from '@/lib/dinheiro';
import { tomDoTipo } from '@/lib/tomDoValor';
import {
  categoriasDoFiltro,
  filtrarLancamentos,
  lerFiltros,
  mudarFiltros,
  opcoesDeCategoria,
  opcoesDeConta,
  parametrosDosFiltros,
  SEM_FILTROS,
  temFiltro,
  type Filtros,
} from '@/features/conta/lib/filtrosLancamentos';
import { estadoDeVolta, type EstadoDeVolta } from '@/lib/voltarPara';
import { useCategorias } from '@/hooks/useCategorias';
import { useDialogoDaLista } from '@/hooks/useDialogoDaLista';
import { useMes } from '@/hooks/useMes';
import { mesDaData } from '@/lib/datas';
import { CHAVES } from '@/lib/chavesConsulta';
import { mensagemErro } from '@/lib/errosApi';
import { ACAO_DA_LINHA, LINK_PRIMARIO } from '@/lib/estilos';
import { ehMes, formatarMes } from '@/lib/mes';

const BOTAO_TEXTO =
  'font-semibold text-marca underline decoration-marca/30 underline-offset-4 hover:text-texto hover:decoration-current';

/** Receitas, despesas e transferências do mês de todas as contas, do mais novo para o mais antigo. */
export function Lancamentos() {
  const { mes, setMes } = useMes();
  const lancamentos = useLancamentosDoMes(mes);
  // Sem conta ativa, o convite é criar a primeira. As ativas também são as opções do filtro de conta
  const contas = useContas();
  const categoriasAtivas = useCategorias();
  const compras = useComprasPagas(mes);
  const { dialogo, abrir, fechar, concluir, tituloDaLista } = useDialogoDaLista<{
    acao: 'editar' | 'excluir';
    item: LancamentoDoMes;
  }>();

  const movimentacao = dialogo && movimentacaoDoItem(dialogo.item);
  // Editar o resto é em outra tela
  const aExcluir = dialogo && !movimentacao ? dialogo.item : null;

  // Filtros na URL: depois de editar um lançamento, a pessoa volta para a lista como deixou
  const [parametros, setParametros] = useSearchParams();

  // Um link de fora (o gráfico do painel, por exemplo) pode trazer o mês: ele vira o mês do topo e sai da URL, que
  // guarda só os filtros. Sem isso, o link aberto em outra aba mostraria o mês atual.
  const mesDaUrl = parametros.get('mes');
  useEffect(() => {
    if (!ehMes(mesDaUrl)) return;
    setMes(mesDaUrl);
    setParametros(
      (atuais) => {
        atuais.delete('mes');
        return atuais;
      },
      { replace: true },
    );
  }, [mesDaUrl, setMes, setParametros]);
  const itens = lancamentos.data ?? [];
  const opcoesConta = opcoesDeConta(contas.data ?? [], itens);
  const categorias = categoriasDoFiltro(categoriasAtivas.data ?? [], itens, compras.data);
  const filtros = lerFiltros(parametros, opcoesConta, categorias);
  const visiveis = filtrarLancamentos(itens, filtros);
  const comprasVisiveis = filtrarCompras(compras.data ?? [], filtros);
  const linhas = juntarPorData(visiveis, comprasVisiveis);
  // Com categoria, a lista e os totais dependem das compras. Olha a URL: a categoria pode só existir nelas
  const precisaDasCompras = parametros.has('categoria');
  const filtrando = temFiltro(filtros);
  const estadoVolta = estadoDeVolta('lancamentos', parametros.toString());

  function mudar(mudanca: Partial<Filtros>) {
    // Na busca, cada letra troca a entrada do histórico em vez de criar uma: o Voltar continua útil
    setParametros(parametrosDosFiltros(mudarFiltros(filtros, mudanca, categorias)), {
      replace: 'busca' in mudanca,
    });
  }

  const limpar = () => setParametros(parametrosDosFiltros(SEM_FILTROS));

  // Com o filtro "Sem categoria", a linha classificada some da lista. O foco não pode ir para o nada:
  // vai para o campo da próxima linha que tem campo ou, se não houver, para o título da lista.
  const classificando = useRef<{ id: string; seguintes: string[] } | null>(null);
  const idsVisiveis = visiveis.map((item) => item.id).join();
  useEffect(() => {
    const atual = classificando.current;
    if (!atual || idsVisiveis.split(',').includes(atual.id)) return;
    classificando.current = null;
    const proximo = atual.seguintes
      .map((id) => document.getElementById(idDoCampoDeCategoria(id)))
      .find((campo) => campo !== null);
    (proximo ?? tituloDaLista.current)?.focus();
  }, [idsVisiveis, tituloDaLista]);

  function marcarClassificando(id: string) {
    const ids = visiveis.map((item) => item.id);
    classificando.current = { id, seguintes: ids.slice(ids.indexOf(id) + 1) };
  }

  // Se a linha continua na lista (sem filtro ou com erro), o foco fica onde está. Aqui os dados já
  // recarregaram no cache, mas a lista ainda não foi redesenhada: por isso a conferência é no cache.
  const queryClient = useQueryClient();
  function terminouDeClassificar(id: string) {
    if (classificando.current?.id !== id) return;
    const recarregados =
      queryClient.getQueryData<LancamentoDoMes[]>([...CHAVES.lancamentosDoMes, mes]) ?? [];
    if (filtrarLancamentos(recarregados, filtros).some((item) => item.id === id)) {
      classificando.current = null;
    }
  }

  // Sempre na tela, também sem lançamentos ou carregando outro mês: é para onde vai o foco depois de excluir
  const titulo = (
    <h2 id="titulo-da-lista" ref={tituloDaLista} tabIndex={-1} className="sr-only">
      Lançamentos do mês
    </h2>
  );

  return (
    <section className="space-y-6">
      <CabecalhoTela
        comMes
        titulo="Lançamentos"
        subtitulo={<span className="first-letter:uppercase">{formatarMes(mes)}</span>}
        acoes={
          // No celular, quem faz isso é o "+" da barra de baixo
          <Link
            to="/lancamentos/novo"
            state={estadoVolta}
            className={`${LINK_PRIMARIO} max-md:hidden`}
          >
            Novo lançamento
          </Link>
        }
      />

      {titulo}

      {lancamentos.isPending && <SkeletonDeLista texto="Carregando lançamentos…" />}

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
          <div className="space-y-3">
            <FiltrosLancamentos
              filtros={filtros}
              opcoesConta={opcoesConta}
              opcoesCategoria={opcoesDeCategoria(categorias, filtros.tipo)}
              aoMudar={mudar}
            />
            {filtrando && linhas.length > 0 && (
              <button type="button" className={BOTAO_TEXTO} onClick={limpar}>
                Limpar filtros
              </button>
            )}
          </div>

          {precisaDasCompras && compras.isError && (
            <div role="alert" className="rounded-campo bg-alerta-fundo p-3 text-sm text-alerta">
              <p>
                Faltam as compras do cartão, e os totais podem estar errados. Não foi possível
                carregá-las: {mensagemErro(compras.error)}
              </p>
              <button
                type="button"
                className="font-semibold underline"
                onClick={() => compras.refetch()}
              >
                Tentar de novo
              </button>
            </div>
          )}
          {precisaDasCompras && compras.isPending ? (
            // Sem as compras, os totais ainda estariam errados
            <SkeletonDeLista texto="Carregando as compras do cartão…" />
          ) : (
            <>
              {/* Os totais seguem os filtros: filtrando por Mercado, mostram só o gasto com Mercado */}
              <Totais itens={visiveis} compras={comprasVisiveis} />

              {linhas.length === 0 ? (
                <Vazio>
                  <p>Nenhum lançamento com esses filtros.</p>
                  <button type="button" className={`mt-2 ${BOTAO_TEXTO}`} onClick={limpar}>
                    Limpar filtros
                  </button>
                </Vazio>
              ) : (
                <div role="group" aria-labelledby="titulo-da-lista" className="space-y-5">
                  <ListaPorDia
                    itens={linhas}
                    dataDe={(linha) =>
                      linha.tipo === 'compra' ? linha.compra.data : linha.item.data
                    }
                  >
                    {(linha) => {
                      if (linha.tipo === 'compra') {
                        const { compra } = linha;
                        return (
                          <LinhaDaCompra
                            // A mesma compra pode ter duas parcelas pagas no mês
                            key={`${compra.compraId}-${compra.mesFatura}`}
                            compra={compra}
                            estadoVolta={estadoVolta}
                          />
                        );
                      }
                      const { item } = linha;
                      return (
                        <Linha
                          key={item.id}
                          item={item}
                          estadoVolta={estadoVolta}
                          categorias={categoriasAtivas.data}
                          aoEscolherCategoria={() => marcarClassificando(item.id)}
                          aoTerminarCategoria={() => terminouDeClassificar(item.id)}
                          aoEditar={() => abrir({ acao: 'editar', item })}
                          aoExcluir={() => abrir({ acao: 'excluir', item })}
                        />
                      );
                    }}
                  </ListaPorDia>
                </div>
              )}
            </>
          )}
        </>
      )}

      {dialogo && movimentacao && (
        <DialogosDaMovimentacao
          acao={dialogo.acao}
          produtoId={dialogo.item.produtoId!}
          movimentacao={movimentacao}
          aoFechar={fechar}
          aoConcluir={concluir}
        />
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
    </section>
  );
}

/** No celular, nome e valor na mesma linha; do tablet para cima, um embaixo do outro. */
const LINHA_DO_TOTAL = 'flex flex-wrap items-baseline justify-between gap-x-3 sm:block';

/** Transferência e investimento não entram: não são ganho nem gasto (ver totaisDoMes). */
function Totais({ itens, compras }: { itens: LancamentoDoMes[]; compras: CompraPaga[] }) {
  const { receitas, despesas, diferenca } = totaisDoMes(itens, compras);
  const pagamentos = pagamentosDeFatura(itens);
  return (
    <Card como="dl" className="grid gap-x-6 gap-y-2 px-5 py-4 sm:grid-cols-3">
      <div className={LINHA_DO_TOTAL}>
        <dt className="text-sm text-texto-suave">Receitas</dt>
        <dd className="text-lg font-bold" data-testid="total-receitas">
          <Valor valor={receitas} />
        </dd>
      </div>
      <div className={LINHA_DO_TOTAL}>
        <dt className="text-sm text-texto-suave">Despesas</dt>
        <dd className="text-lg font-bold" data-testid="total-despesas">
          <Valor valor={despesas} tom="despesa" />
        </dd>
        {paraCentavos(pagamentos) > 0n && (
          <dd className="w-full text-sm text-texto-suave">
            Inclui <Valor valor={pagamentos} /> de pagamento de fatura
          </dd>
        )}
      </div>
      <div className={LINHA_DO_TOTAL}>
        <dt className="text-sm text-texto-suave">Diferença</dt>
        <dd className="text-lg font-bold" data-testid="total-diferenca">
          <Valor valor={diferenca} />
        </dd>
      </div>
    </Card>
  );
}

type PropsLinha = {
  item: LancamentoDoMes;
  estadoVolta: EstadoDeVolta;
  /** Ativas; sem a lista (carregando ou com erro), a categoria aparece só como texto. */
  categorias: Categoria[] | undefined;
  aoEscolherCategoria: () => void;
  aoTerminarCategoria: () => void;
  /** Só aplicação e resgate: o resto se edita em outra tela. */
  aoEditar: () => void;
  aoExcluir: () => void;
};

function Linha({
  item,
  estadoVolta,
  categorias,
  aoEscolherCategoria,
  aoTerminarCategoria,
  aoEditar,
  aoExcluir,
}: PropsLinha) {
  const titulo = tituloDoItemDoMes(item);
  const ehTransferencia = item.tipo === 'TRANSFERENCIA';
  const ehPagamento = item.tipo === 'PAGAMENTO_FATURA';
  const semCategoria = ehTransferencia || ehPagamento;
  const somenteConsulta = itemSomenteConsulta(item);
  // A edição busca o item no extrato do mês da data; a transferência, no extrato da conta de origem
  const mesDoItem = mesDaData(item.data);
  const editarEm = ehTransferencia
    ? `/contas/${item.conta.id}/transferencias/${item.transferenciaId}/editar?mes=${mesDoItem}`
    : `/contas/${item.conta.id}/lancamentos/${item.id}/editar?mes=${mesDoItem}`;
  // Receita e despesa de conta ativa trocam a categoria ali mesmo; o resto mostra só o texto
  const trocaCategoria = !semCategoria && !somenteConsulta && categorias !== undefined;
  const categoria =
    semCategoria || trocaCategoria ? null : (item.categoria?.nome ?? 'Sem categoria');

  return (
    <LinhaDeLista
      icone={
        <IconeDoLancamento
          tipo={item.tipo}
          investimento={naturezaDaTransferencia(item) !== null}
          categoria={item.categoria}
        />
      }
      titulo={
        <p className="flex flex-wrap items-center gap-2">
          <span className="min-w-0 break-words">{titulo}</span>
          {somenteConsulta && <Selo tom="neutro">Arquivada</Selo>}
        </p>
      }
      detalhe={
        <>
          <p>{[contasDoItem(item), categoria].filter(Boolean).join(' · ')}</p>
          {trocaCategoria && (
            <CategoriaDaLinha
              item={item}
              titulo={titulo}
              categorias={categorias}
              aoEscolher={aoEscolherCategoria}
              aoTerminar={aoTerminarCategoria}
            />
          )}
        </>
      }
      valor={
        // Na visão geral a transferência não sai nem entra: fica sem sinal
        <Valor
          valor={item.valor}
          tom={tomDoTipo(item.tipo)}
          comSinal={item.tipo !== 'TRANSFERENCIA'}
        />
      }
      acoes={
        !somenteConsulta && (
          <>
            {movimentacaoDoItem(item) ? (
              <button
                type="button"
                aria-label={`Editar ${titulo}`}
                className={ACAO_DA_LINHA}
                onClick={aoEditar}
              >
                <IconeEditar />
              </button>
            ) : podeEditar(item) ? (
              <Link
                to={editarEm}
                state={estadoVolta}
                aria-label={`Editar ${titulo}`}
                className={ACAO_DA_LINHA}
              >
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
