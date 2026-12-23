import { Link, useLocation, useParams, useSearchParams } from 'react-router-dom';
import type { Cartao } from '@/api/cartoes';
import { ApiError } from '@/api/client';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Card } from '@/components/ui/Card';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Selo, type TomDoSelo } from '@/components/ui/Selo';
import { SkeletonDeLista } from '@/components/ui/Skeleton';
import { Vazio } from '@/components/ui/Vazio';
import type { Fatura, ItemDaFatura } from '@/features/cartao/api/faturas';
import { ComCartao } from '@/features/cartao/components/ComCartao';
import { DialogoAjustarDatas } from '@/features/cartao/components/DialogoAjustarDatas';
import { DialogoExcluirCompra } from '@/features/cartao/components/DialogoExcluirCompra';
import { DialogoPagarFatura } from '@/components/dialogos/DialogoPagarFatura';
import { LinhaDaFatura } from '@/features/cartao/components/LinhaDaFatura';
import { LinhaDoCredito } from '@/features/cartao/components/LinhaDoCredito';
import { PrevisaoDaFatura } from '@/features/cartao/components/PrevisaoDaFatura';
import { useFatura, useFaturas } from '@/features/cartao/hooks/useFaturas';
import { textoDoTotal } from '@/features/cartao/lib/textosCartao';
import {
  avisoDoCredito,
  rotuloDaSituacao,
  temParcelaPaga,
} from '@/features/cartao/lib/textosFatura';
import { useAviso } from '@/hooks/useAviso';
import { useCategorias } from '@/hooks/useCategorias';
import { useDialogoDaLista } from '@/hooks/useDialogoDaLista';
import { useMes } from '@/hooks/useMes';
import { mesDaData } from '@/lib/datas';
import { mensagemErro } from '@/lib/errosApi';
import { LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';
import { formatarData } from '@/lib/formatadores';
import { ehMes, formatarMes, somarMeses, type Mes } from '@/lib/mes';
import { destinoDeVolta, estadoDeVolta } from '@/lib/voltarPara';

/** Rota: /cartoes/:cartaoId?fatura=AAAA-MM. Sem o mês, abre a fatura que recebe as compras de hoje. */
export function FaturaDoCartao() {
  const { cartaoId = '' } = useParams();
  return (
    <section className="space-y-6">
      <ComCartao cartaoId={cartaoId} incluirArquivados>
        {(cartao) => <Tela cartao={cartao} />}
      </ComCartao>
    </section>
  );
}

/**
 * Tem a própria navegação, separada do mês do topo do app: a fatura de janeiro tem compras de dezembro, e ligar uma
 * coisa à outra confundiria as duas.
 */
function Tela({ cartao }: { cartao: Cartao }) {
  const [parametros, setParametros] = useSearchParams();
  // Quem veio de Lançamentos volta para lá, com os filtros que estavam ligados
  const estado: unknown = useLocation().state;
  const daUrl = parametros.get('fatura');
  const mes = ehMes(daUrl) ? daUrl : cartao.faturaAtual.mesReferencia;
  const fatura = useFatura(cartao.id, mes);
  const todas = useFaturas(cartao.id);

  // Sem a lista, as setas continuam: a API responde 404 para um mês antes do primeiro
  const primeira = todas.data?.at(0)?.mesReferencia;
  const ultima = todas.data?.at(-1)?.mesReferencia;
  const irPara = (novo: Mes) => setParametros({ fatura: novo }, { replace: true, state: estado });
  const naoExiste = fatura.error instanceof ApiError && fatura.error.status === 404;

  return (
    <>
      <CabecalhoTela
        comValores
        titulo={cartao.nome}
        voltarPara={destinoDeVolta(estado, '/cartoes', cartao.id)}
        acoes={
          <>
            {!cartao.arquivado && (
              <Link to={`/cartoes/${cartao.id}/compras/nova`} className={LINK_PRIMARIO}>
                Nova compra
              </Link>
            )}
            <Link
              to={`/cartoes/${cartao.id}/parceladas`}
              state={estadoDeVolta('fatura', `fatura=${mes}`)}
              className={LINK_SECUNDARIO}
            >
              Compras parceladas
            </Link>
            {!cartao.arquivado && (
              <Link to={`/cartoes/${cartao.id}/editar`} className={LINK_SECUNDARIO}>
                Editar cartão
              </Link>
            )}
          </>
        }
      />

      {cartao.arquivado && (
        <p role="note" className="rounded-campo bg-fundo p-3 text-sm text-texto-suave">
          Cartão arquivado: só para consulta. Desarquive para voltar a usá-lo.
        </p>
      )}

      <nav aria-label="Faturas" className="flex items-center justify-between gap-2">
        <Seta
          rotulo="Fatura anterior"
          simbolo="‹"
          desativada={primeira !== undefined && mes <= primeira}
          aoClicar={() => irPara(somarMeses(mes, -1))}
        />
        <h2 className="text-center text-lg font-semibold" aria-live="polite">
          Fatura de {formatarMes(mes)}
        </h2>
        <Seta
          rotulo="Próxima fatura"
          simbolo="›"
          desativada={ultima !== undefined && mes >= ultima}
          aoClicar={() => irPara(somarMeses(mes, 1))}
        />
      </nav>

      {fatura.isPending && <SkeletonDeLista texto="Carregando fatura…" />}
      {naoExiste && (
        <Vazio>
          <p>O cartão não tem fatura nesse mês.</p>
          <LinkTexto to={`/cartoes/${cartao.id}`} className="mt-2 inline-block">
            Ver a fatura atual
          </LinkTexto>
        </Vazio>
      )}
      {fatura.isError && !naoExiste && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar a fatura: ${mensagemErro(fatura.error)}`}
          aoTentarDeNovo={() => fatura.refetch()}
        />
      )}
      {fatura.isSuccess && (
        <Conteudo
          cartao={cartao}
          fatura={fatura.data}
          parcelaPaga={(item) => temParcelaPaga(item, todas.data ?? [])}
        />
      )}
    </>
  );
}

function Seta({
  rotulo,
  simbolo,
  desativada,
  aoClicar,
}: {
  rotulo: string;
  simbolo: string;
  desativada: boolean;
  aoClicar: () => void;
}) {
  return (
    <button
      type="button"
      aria-label={rotulo}
      disabled={desativada}
      onClick={aoClicar}
      className="size-11 shrink-0 rounded-campo border border-borda bg-superficie text-xl hover:bg-fundo disabled:opacity-40"
    >
      {simbolo}
    </button>
  );
}

const TOM_DA_SITUACAO: Record<Fatura['situacao'], TomDoSelo> = {
  FUTURA: 'neutro',
  ABERTA: 'marca',
  FECHADA: 'alerta',
  ATRASADA: 'erro',
  PAGA: 'sucesso',
  SEM_COBRANCA: 'neutro',
};

type Dialogo = { acao: 'pagar' } | { acao: 'ajustar' } | { acao: 'excluir'; item: ItemDaFatura };

function Conteudo({
  cartao,
  fatura,
  parcelaPaga,
}: {
  cartao: Cartao;
  fatura: Fatura;
  parcelaPaga: (item: ItemDaFatura) => boolean;
}) {
  const categorias = useCategorias();
  const { setMes } = useMes();
  const avisar = useAviso();
  const { dialogo, abrir, fechar, concluir, tituloDaLista } = useDialogoDaLista<Dialogo>();
  const paga = fatura.situacao === 'PAGA';
  // O cartão arquivado também não muda: só a categoria
  const travada = paga || fatura.quitadaNaFatura !== null || cartao.arquivado;
  const temCredito = fatura.creditoAnterior !== '0.00';
  const aviso = avisoDoCredito(fatura);
  const aPagar = fatura.situacao === 'FECHADA' || fatura.situacao === 'ATRASADA';

  return (
    <>
      <Card className="flex flex-wrap items-end justify-between gap-4 p-5">
        <div className="space-y-2">
          <p>
            <Selo tom={TOM_DA_SITUACAO[fatura.situacao]}>{rotuloDaSituacao(fatura)}</Selo>
          </p>
          <p className="text-3xl font-bold tabular-nums" data-testid="total-da-fatura">
            {textoDoTotal(fatura.total)}
          </p>
          {aviso && <p className="text-sm font-medium">{aviso}</p>}
          {!cartao.arquivado && (
            <PrevisaoDaFatura cartaoId={cartao.id} mes={fatura.mesReferencia} />
          )}
          <p className="text-sm text-texto-suave">
            Fechamento: {formatarData(fatura.fechamento)}
            {fatura.fechamentoAjustado && ' (ajustado)'}
            <br />
            Vencimento: {formatarData(fatura.vencimento)}
            {fatura.vencimentoAjustado && ' (ajustado)'}
          </p>
          {fatura.fechamentoAjustado && (
            <p className="text-sm text-texto-suave">
              Fechamento ajustado: compras a partir de {formatarData(fatura.fechamento)} vão para a
              próxima fatura.
            </p>
          )}
        </div>
        {!travada && (
          <div className="flex flex-wrap gap-2">
            {aPagar && (
              <button
                type="button"
                className={LINK_PRIMARIO}
                onClick={() => abrir({ acao: 'pagar' })}
              >
                Pagar fatura
              </button>
            )}
            <button
              type="button"
              className={LINK_SECUNDARIO}
              onClick={() => abrir({ acao: 'ajustar' })}
            >
              Ajustar datas
            </button>
          </div>
        )}
      </Card>

      {paga && fatura.pagamento && (
        <p role="note" className="rounded-campo bg-fundo p-3 text-sm text-texto-suave">
          Para mudar esta fatura, exclua o pagamento em{' '}
          <LinkTexto
            to="/lancamentos"
            // Abre Lançamentos no mês em que o pagamento está
            onClick={() => setMes(mesDaData(fatura.pagamento!.data))}
          >
            Lançamentos
          </LinkTexto>
          . A categoria pode mudar sempre.
        </p>
      )}

      {fatura.quitadaNaFatura && (
        <p role="note" className="rounded-campo bg-fundo p-3 text-sm text-texto-suave">
          Esta fatura foi quitada junto com a de{' '}
          <LinkTexto to={`/cartoes/${cartao.id}?fatura=${fatura.quitadaNaFatura}`}>
            {formatarMes(fatura.quitadaNaFatura)}
          </LinkTexto>
          , que já foi paga. Para mudar esta, exclua o pagamento daquela. A categoria pode mudar
          sempre.
        </p>
      )}

      <h2 ref={tituloDaLista} tabIndex={-1} className="sr-only">
        Compras da fatura
      </h2>
      {(temCredito || fatura.itens.length > 0) && (
        <Card como="ul" aria-label="Compras da fatura" className="divide-y divide-borda">
          {temCredito && (
            <LinhaDoCredito mes={fatura.mesReferencia} credito={fatura.creditoAnterior} />
          )}
          {fatura.itens.map((item) => (
            <LinhaDaFatura
              key={item.compraId}
              cartaoId={fatura.cartaoId}
              mes={fatura.mesReferencia}
              item={item}
              categorias={categorias.data}
              somenteConsulta={travada}
              parcelaPaga={parcelaPaga(item)}
              aoExcluir={() => abrir({ acao: 'excluir', item })}
            />
          ))}
        </Card>
      )}
      {fatura.itens.length === 0 && <Vazio>Nenhuma compra nesta fatura.</Vazio>}

      {dialogo?.acao === 'pagar' && (
        <DialogoPagarFatura
          cartao={cartao}
          fatura={fatura}
          aoFechar={fechar}
          aoConcluir={() => {
            avisar(`Fatura de ${formatarMes(fatura.mesReferencia)} paga.`);
            concluir();
          }}
        />
      )}
      {dialogo?.acao === 'ajustar' && <DialogoAjustarDatas fatura={fatura} aoFechar={fechar} />}
      {dialogo?.acao === 'excluir' && (
        <DialogoExcluirCompra item={dialogo.item} aoFechar={fechar} aoExcluir={concluir} />
      )}
    </>
  );
}
