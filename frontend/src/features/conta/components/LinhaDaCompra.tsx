import { Link } from 'react-router-dom';
import { Valor } from '@/components/ui/Valor';
import type { CompraPaga } from '@/features/conta/api/comprasPagas';
import { detalhesDaCompra, tituloDaCompra } from '@/features/conta/lib/comprasPagas';
import type { EstadoDeVolta } from '@/lib/voltarPara';

type Props = { compra: CompraPaga; estadoVolta: EstadoDeVolta };

/** Compra do cartão na lista de Lançamentos: só leva para a fatura, onde ela se edita. */
export function LinhaDaCompra({ compra, estadoVolta }: Props) {
  const titulo = tituloDaCompra(compra);
  return (
    <li>
      <Link
        to={`/cartoes/${compra.cartao.id}?fatura=${compra.mesFatura}`}
        state={estadoVolta}
        aria-label={`Ver na fatura: ${titulo}`}
        className="flex items-center justify-between gap-3 p-4 hover:bg-fundo"
      >
        <div className="min-w-0 flex-1">
          <p className="font-medium">
            <span>{titulo}</span>
          </p>
          <p className="text-sm text-texto-suave">{detalhesDaCompra(compra)}</p>
        </div>
        {/* O estorno devolve dinheiro, mas não é receita: fica neutro */}
        <Valor
          valor={compra.valor}
          tom={compra.tipo === 'ESTORNO' ? 'neutro' : 'despesa'}
          className="font-semibold"
        />
      </Link>
    </li>
  );
}
