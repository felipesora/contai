import { Link } from 'react-router-dom';
import type { Categoria } from '@/api/categorias';
import { EtiquetaCategoria } from '@/components/form/EtiquetaCategoria';
import { IconeEditar, IconeExcluir } from '@/components/ui/Icones';
import type { ItemDaFatura } from '@/features/cartao/api/faturas';
import { useTrocarCategoriaDaCompra } from '@/features/cartao/hooks/useFaturas';
import type { EstadoDoEstorno } from '@/features/cartao/lib/esquemasCompra';
import { tituloDoItem } from '@/features/cartao/lib/textosFatura';
import { Valor } from '@/components/ui/Valor';
import { ehNegativo, negar } from '@/lib/dinheiro';
import { ACAO_DA_LINHA } from '@/lib/estilos';
import { formatarData, formatarMoeda } from '@/lib/formatadores';
import type { Mes } from '@/lib/mes';

type Props = {
  cartaoId: string;
  /** O mês da fatura na tela. */
  mes: Mes;
  item: ItemDaFatura;
  /** Ativas; sem a lista (carregando ou com erro), a categoria aparece só como texto. */
  categorias: Categoria[] | undefined;
  /** Fatura paga ou cartão arquivado: só a categoria muda. */
  somenteConsulta: boolean;
  /** Outra parcela da compra está numa fatura paga: a compra não muda mais, mas aceita estorno. */
  parcelaPaga: boolean;
  aoExcluir: () => void;
};

export function LinhaDaFatura({
  cartaoId,
  mes,
  item,
  categorias,
  somenteConsulta,
  parcelaPaga,
  aoExcluir,
}: Props) {
  const trocar = useTrocarCategoriaDaCompra(item.compraId);
  const titulo = tituloDoItem(item);
  const ehEstorno = item.tipo === 'ESTORNO';
  const estado: EstadoDoEstorno = {
    estorno: { descricao: item.descricao, categoriaId: item.categoria?.id ?? null },
  };

  return (
    <li className="space-y-2 p-4">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0 flex-1">
          <p className="font-medium">{titulo}</p>
          <p className="text-sm text-texto-suave">
            {[
              formatarData(item.data),
              ehEstorno && 'Estorno',
              item.parcelas > 1 && `${item.parcela}\u00a0de\u00a0${item.parcelas}`,
              !categorias && (item.categoria?.nome ?? 'Sem categoria'),
            ]
              .filter(Boolean)
              .join(' · ')}
          </p>
        </div>
        {ehEstorno ? (
          <Valor valor={item.valor} tom="receita" comSinal className="shrink-0 font-semibold" />
        ) : (
          <p className="shrink-0 font-semibold tabular-nums">
            {formatarMoeda(semSinal(item.valor))}
          </p>
        )}
        {!somenteConsulta && !parcelaPaga && (
          <div className="-my-2 -mr-2 flex shrink-0">
            <Link
              to={`/cartoes/${cartaoId}/compras/${item.compraId}/editar?fatura=${mes}`}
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
      </div>

      <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-2">
        {categorias && (
          <EtiquetaCategoria
            titulo={titulo}
            tipo="DESPESA"
            atual={item.categoria}
            categorias={categorias}
            trocar={trocar}
          />
        )}
        {!somenteConsulta && !ehEstorno && (
          <Link
            to={`/cartoes/${cartaoId}/compras/nova`}
            state={estado}
            aria-label={`Registrar estorno de ${titulo}`}
            className="text-sm font-semibold text-marca underline underline-offset-4"
          >
            Registrar estorno
          </Link>
        )}
      </div>
      {!somenteConsulta && parcelaPaga && (
        <p className="text-sm text-texto-suave">
          Tem parcela em fatura paga: só a categoria pode mudar.
        </p>
      )}
    </li>
  );
}

/** Na fatura, a compra aparece positiva, como no app do banco. */
const semSinal = (valor: string) => (ehNegativo(valor) ? negar(valor) : valor);
