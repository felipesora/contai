import { Link } from 'react-router-dom';
import type { Cartao, FaturaResumida } from '@/api/cartoes';
import { Card } from '@/components/ui/Card';
import { IconeArquivar, IconeEditar, IconeExcluir } from '@/components/ui/Icones';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { CartaoVisual } from '@/features/cartao/components/CartaoVisual';
import { PrevisaoDaFatura } from '@/features/cartao/components/PrevisaoDaFatura';
import {
  regraNoCartao,
  textoDoLimite,
  textoDoTotal,
  textoDoVencimento,
} from '@/features/cartao/lib/textosCartao';
import { useValoresOcultos } from '@/hooks/useValoresOcultos';
import { ACAO_DA_LINHA, AREA_DE_TOQUE, LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';
import { formatarData } from '@/lib/formatadores';
import { formatarMes, somarMeses } from '@/lib/mes';
import { estadoDeVolta } from '@/lib/voltarPara';

type Props = {
  cartao: Cartao;
  aoPagar: (fatura: FaturaResumida) => void;
  aoArquivar: () => void;
  aoExcluir: () => void;
};

export function ItemCartao({ cartao, aoPagar, aoArquivar, aoExcluir }: Props) {
  const ocultos = useValoresOcultos();
  const { nome, fechamento, vencimento, conta, faturaAtual, aPagar, limite, limiteDisponivel } =
    cartao;
  return (
    <Card como="li" className="min-w-0 space-y-4 p-4 sm:p-5">
      <div className="max-w-100">
        <CartaoVisual
          nome={nome}
          fecha={regraNoCartao(fechamento.tipo, fechamento.numero)}
          vence={regraNoCartao(vencimento.tipo, vencimento.numero)}
        />
      </div>
      <div className="flex items-start gap-3">
        <div className="min-w-0 flex-1">
          <h3 className="font-semibold break-words">
            <LinkTexto to={`/cartoes/${cartao.id}`} className={AREA_DE_TOQUE}>
              {nome}
            </LinkTexto>
          </h3>
          <p className="text-sm break-words text-texto-suave">Paga com {conta.nome}</p>
        </div>
        <div className="-mr-2 flex shrink-0">
          <Link
            to={`/cartoes/${cartao.id}/editar`}
            aria-label={`Editar ${nome}`}
            className={ACAO_DA_LINHA}
          >
            <IconeEditar />
          </Link>
          <button
            type="button"
            aria-label={`Arquivar ${nome}`}
            className={ACAO_DA_LINHA}
            onClick={aoArquivar}
          >
            <IconeArquivar />
          </button>
          <button
            type="button"
            aria-label={`Excluir ${nome}`}
            className={`${ACAO_DA_LINHA} hover:text-erro`}
            onClick={aoExcluir}
          >
            <IconeExcluir />
          </button>
        </div>
      </div>

      {conta.arquivada && (
        <p className="text-sm font-medium text-alerta">Conta arquivada. Escolha outra.</p>
      )}

      {aPagar.length > 0 && (
        <ul aria-label={`Faturas a pagar de ${nome}`} className="space-y-2">
          {aPagar.map((fatura) => (
            <FaturaAPagar
              key={fatura.mesReferencia}
              cartaoId={cartao.id}
              fatura={fatura}
              aoPagar={() => aoPagar(fatura)}
            />
          ))}
        </ul>
      )}

      <Link to={`/cartoes/${cartao.id}`} className="block rounded-campo hover:bg-fundo">
        <p className="text-sm text-texto-suave">Fatura atual</p>
        <p className="text-3xl font-bold tabular-nums">{textoDoTotal(faturaAtual.total)}</p>
        <p className="text-sm text-texto-suave">
          Fecha em {formatarData(faturaAtual.fechamento)} · {textoDoVencimento(faturaAtual)}
        </p>
      </Link>

      <PrevisaoDaFatura cartaoId={cartao.id} mes={faturaAtual.mesReferencia} />

      {limite !== null && limiteDisponivel !== null && (
        <p
          className={`text-sm tabular-nums ${!ocultos && limiteDisponivel.startsWith('-') ? 'font-medium text-erro' : 'text-texto-suave'}`}
        >
          {textoDoLimite(limiteDisponivel, limite)}
        </p>
      )}

      <div className="flex flex-wrap items-center gap-3">
        <Link
          to={`/cartoes/${cartao.id}/compras/nova`}
          aria-label={`Nova compra em ${nome}`}
          className={LINK_SECUNDARIO}
        >
          Nova compra
        </Link>
        {/* A paga some da lista: este link leva a ela pela tela da fatura, que navega entre os meses */}
        <LinkTexto
          to={`/cartoes/${cartao.id}?fatura=${somarMeses(faturaAtual.mesReferencia, -1)}`}
          className="inline-flex min-h-11 items-center text-sm"
        >
          Ver faturas anteriores
        </LinkTexto>
        <LinkTexto
          to={`/cartoes/${cartao.id}/parceladas`}
          state={estadoDeVolta('cartoes')}
          aria-label={`Compras parceladas de ${nome}`}
          className="inline-flex min-h-11 items-center text-sm"
        >
          Compras parceladas
        </LinkTexto>
      </div>
    </Card>
  );
}

function FaturaAPagar({
  cartaoId,
  fatura,
  aoPagar,
}: {
  cartaoId: string;
  fatura: FaturaResumida;
  aoPagar: () => void;
}) {
  const cor =
    fatura.situacao === 'ATRASADA' ? 'bg-erro-fundo text-erro' : 'bg-alerta-fundo text-alerta';
  return (
    <li className={`space-y-3 rounded-campo p-3 ${cor}`}>
      <Link
        to={`/cartoes/${cartaoId}?fatura=${fatura.mesReferencia}`}
        className="flex min-h-11 items-center justify-between gap-3"
      >
        <div className="min-w-0 text-sm">
          <p className="font-semibold">A pagar: fatura de {formatarMes(fatura.mesReferencia)}</p>
          <p>{textoDoVencimento(fatura)}</p>
        </div>
        <p className="shrink-0 font-bold tabular-nums">{textoDoTotal(fatura.total)}</p>
      </Link>
      <button type="button" className={LINK_PRIMARIO} onClick={aoPagar}>
        Pagar fatura
      </button>
    </li>
  );
}
