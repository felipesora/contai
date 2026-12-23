import { Link } from 'react-router-dom';
import type { Categoria } from '@/api/categorias';
import { EtiquetaCategoria } from '@/components/form/EtiquetaCategoria';
import { IconeCategoria } from '@/components/ui/IconeCategoria';
import { IconeEditar, IconeExcluir } from '@/components/ui/Icones';
import { LinhaDeLista } from '@/components/ui/LinhaDeLista';
import type { ItemDaFatura } from '@/features/cartao/api/faturas';
import { useTrocarCategoriaDaCompra } from '@/features/cartao/hooks/useFaturas';
import type { EstadoDoEstorno } from '@/features/cartao/lib/esquemasCompra';
import { tituloDoItem } from '@/features/cartao/lib/textosFatura';
import { Valor } from '@/components/ui/Valor';
import { ehNegativo, negar } from '@/lib/dinheiro';
import { ACAO_DA_LINHA } from '@/lib/estilos';
import { formatarData } from '@/lib/formatadores';
import type { Mes } from '@/lib/mes';
import { numeroDaParcela } from '@/lib/parcela';

type Props = {
  cartaoId: string;
  /** O mês da fatura na tela. */
  mes: Mes;
  item: ItemDaFatura;
  /** Ativas; sem a lista (carregando ou com erro), a categoria aparece só como texto. */
  categorias: Categoria[] | undefined;
  /** Fatura paga, quitada junto com uma paga ou cartão arquivado: só a categoria muda. */
  somenteConsulta: boolean;
  /** Outra parcela da compra está numa fatura paga ou quitada: a compra não muda mais, mas aceita estorno. */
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
    estorno: {
      descricao: item.descricao,
      categoriaId: item.categoria?.id ?? null,
      compra: {
        valor: item.valorDaCompra,
        parcelas: item.parcelas,
        parcelasAnteriores: item.parcelasAnteriores,
      },
    },
  };

  return (
    <LinhaDeLista
      icone={<IconeCategoria nome={item.categoria?.nome ?? null} />}
      titulo={titulo}
      detalhe={
        <>
          <p>
            {[
              formatarData(item.data),
              ehEstorno && 'Estorno',
              numeroDaParcela(item),
              !categorias && (item.categoria?.nome ?? 'Sem categoria'),
            ]
              .filter(Boolean)
              .join(' · ')}
          </p>
          {categorias && (
            <EtiquetaCategoria
              titulo={titulo}
              tipo="DESPESA"
              atual={item.categoria}
              categorias={categorias}
              trocar={trocar}
            />
          )}
          {!somenteConsulta && parcelaPaga && (
            <p className="mt-1">
              Tem parcela em fatura paga ou quitada: só a categoria pode mudar.
            </p>
          )}
        </>
      }
      valor={
        ehEstorno ? (
          <Valor valor={item.valor} tom="receita" comSinal />
        ) : (
          <Valor valor={semSinal(item.valor)} neutro />
        )
      }
      acoes={
        !somenteConsulta && (
          <>
            {!ehEstorno && (
              <Link
                to={`/cartoes/${cartaoId}/compras/nova`}
                state={estado}
                aria-label={`Registrar estorno de ${titulo}`}
                className="inline-flex min-h-11 items-center px-2 text-sm font-semibold text-marca underline underline-offset-4"
              >
                Registrar estorno
              </Link>
            )}
            {!parcelaPaga && (
              <>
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
              </>
            )}
          </>
        )
      }
    />
  );
}

/** Na fatura, a compra aparece positiva, como no app do banco. */
const semSinal = (valor: string) => (ehNegativo(valor) ? negar(valor) : valor);
