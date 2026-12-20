import { useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import type { Cartao } from '@/api/cartoes';
import { ApiError } from '@/api/client';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import type { Fatura, ItemDaFatura } from '@/features/cartao/api/faturas';
import { ComCartao } from '@/features/cartao/components/ComCartao';
import { DialogoAjustarDatas } from '@/features/cartao/components/DialogoAjustarDatas';
import { DialogoExcluirCompra } from '@/features/cartao/components/DialogoExcluirCompra';
import { LinhaDaFatura } from '@/features/cartao/components/LinhaDaFatura';
import { useFatura, useFaturas } from '@/features/cartao/hooks/useFaturas';
import { textoDoTotal } from '@/features/cartao/lib/textosCartao';
import { rotuloDaSituacao, temParcelaPaga } from '@/features/cartao/lib/textosFatura';
import { useCategorias } from '@/hooks/useCategorias';
import { mensagemErro } from '@/lib/errosApi';
import { LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';
import { formatarData } from '@/lib/formatadores';
import { ehMes, formatarMes, somarMeses, type Mes } from '@/lib/mes';

/** Rota: /cartoes/:cartaoId?fatura=AAAA-MM. Sem o mês, abre a fatura que recebe as compras de hoje. */
export function FaturaDoCartao() {
  const { cartaoId = '' } = useParams();
  return (
    <section className="space-y-6">
      <ComCartao cartaoId={cartaoId}>{(cartao) => <Tela cartao={cartao} />}</ComCartao>
    </section>
  );
}

/**
 * Tem a própria navegação, separada do mês do topo do app: a fatura de janeiro tem compras de dezembro, e ligar uma
 * coisa à outra confundiria as duas.
 */
function Tela({ cartao }: { cartao: Cartao }) {
  const [parametros, setParametros] = useSearchParams();
  const daUrl = parametros.get('fatura');
  const mes = ehMes(daUrl) ? daUrl : cartao.faturaAtual.mesReferencia;
  const fatura = useFatura(cartao.id, mes);
  const todas = useFaturas(cartao.id);

  // Sem a lista, as setas continuam: a API responde 404 para um mês antes do primeiro
  const primeira = todas.data?.at(0)?.mesReferencia;
  const ultima = todas.data?.at(-1)?.mesReferencia;
  const irPara = (novo: Mes) => setParametros({ fatura: novo }, { replace: true });
  const naoExiste = fatura.error instanceof ApiError && fatura.error.status === 404;

  return (
    <>
      <CabecalhoTela
        titulo={cartao.nome}
        voltarPara="/cartoes"
        acoes={
          <>
            <Link to={`/cartoes/${cartao.id}/compras/nova`} className={LINK_PRIMARIO}>
              Nova compra
            </Link>
            <Link to={`/cartoes/${cartao.id}/editar`} className={LINK_SECUNDARIO}>
              Editar cartão
            </Link>
          </>
        }
      />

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

      {fatura.isPending && <Carregando texto="Carregando fatura…" />}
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

const COR_DA_SITUACAO: Record<Fatura['situacao'], string> = {
  FUTURA: 'bg-fundo text-texto-suave',
  ABERTA: 'bg-marca/10 text-marca',
  FECHADA: 'bg-alerta-fundo text-alerta',
  ATRASADA: 'bg-erro-fundo text-erro',
  PAGA: 'bg-sucesso-fundo text-sucesso',
  SEM_COBRANCA: 'bg-fundo text-texto-suave',
};

function Conteudo({
  fatura,
  parcelaPaga,
}: {
  fatura: Fatura;
  parcelaPaga: (item: ItemDaFatura) => boolean;
}) {
  const categorias = useCategorias();
  const [ajustando, setAjustando] = useState(false);
  const [aExcluir, setAExcluir] = useState<ItemDaFatura | null>(null);
  const paga = fatura.situacao === 'PAGA';

  return (
    <>
      <div className="flex flex-wrap items-end justify-between gap-4 rounded-2xl border border-borda bg-superficie p-5">
        <div className="space-y-2">
          <p
            className={`inline-block rounded-full px-3 py-1 text-xs font-semibold ${COR_DA_SITUACAO[fatura.situacao]}`}
          >
            {rotuloDaSituacao(fatura)}
          </p>
          <p className="text-3xl font-bold tabular-nums" data-testid="total-da-fatura">
            {textoDoTotal(fatura.total)}
          </p>
          <p className="text-sm text-texto-suave">
            Fechamento: {formatarData(fatura.fechamento)}
            {fatura.fechamentoAjustado && ' (ajustado)'}
            <br />
            Vencimento: {formatarData(fatura.vencimento)}
            {fatura.vencimentoAjustado && ' (ajustado)'}
          </p>
        </div>
        {!paga && (
          <button type="button" className={LINK_SECUNDARIO} onClick={() => setAjustando(true)}>
            Ajustar datas
          </button>
        )}
      </div>

      {paga && (
        <p role="note" className="rounded-campo bg-fundo p-3 text-sm text-texto-suave">
          Para mudar esta fatura, exclua o pagamento em Lançamentos. A categoria pode mudar sempre.
        </p>
      )}

      {fatura.itens.length === 0 ? (
        <Vazio>Nenhuma compra nesta fatura.</Vazio>
      ) : (
        <ul
          aria-label="Compras da fatura"
          className="divide-y divide-borda rounded-2xl border border-borda bg-superficie"
        >
          {fatura.itens.map((item) => (
            <LinhaDaFatura
              key={item.compraId}
              cartaoId={fatura.cartaoId}
              mes={fatura.mesReferencia}
              item={item}
              categorias={categorias.data}
              faturaPaga={paga}
              parcelaPaga={parcelaPaga(item)}
              aoExcluir={() => setAExcluir(item)}
            />
          ))}
        </ul>
      )}

      {ajustando && <DialogoAjustarDatas fatura={fatura} aoFechar={() => setAjustando(false)} />}
      {aExcluir && <DialogoExcluirCompra item={aExcluir} aoFechar={() => setAExcluir(null)} />}
    </>
  );
}
