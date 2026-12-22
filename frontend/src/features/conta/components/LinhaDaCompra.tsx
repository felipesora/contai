import { Link } from 'react-router-dom';
import { IconeCategoria } from '@/components/ui/IconeCategoria';
import { LinhaDeLista } from '@/components/ui/LinhaDeLista';
import { Valor } from '@/components/ui/Valor';
import type { CompraPaga } from '@/features/conta/api/comprasPagas';
import { detalhesDaCompra, tituloDaCompra } from '@/features/conta/lib/comprasPagas';
import type { EstadoDeVolta } from '@/lib/voltarPara';

type Props = { compra: CompraPaga; estadoVolta: EstadoDeVolta };

/** Compra do cartão na lista de Lançamentos: só leva para a fatura, onde ela se edita. */
export function LinhaDaCompra({ compra, estadoVolta }: Props) {
  const titulo = tituloDaCompra(compra);
  return (
    <LinhaDeLista
      icone={<IconeCategoria nome={compra.categoria?.nome ?? null} />}
      titulo={
        // O after cobre a linha inteira: dá para clicar em qualquer ponto dela
        <Link
          to={`/cartoes/${compra.cartao.id}?fatura=${compra.mesFatura}`}
          state={estadoVolta}
          aria-label={`Ver na fatura: ${titulo}`}
          className="outline-none after:absolute after:inset-0 hover:after:bg-texto/5 focus-visible:after:outline-2 focus-visible:after:-outline-offset-2 focus-visible:after:outline-marca"
        >
          {titulo}
        </Link>
      }
      detalhe={detalhesDaCompra(compra)}
      valor={
        // O estorno devolve dinheiro, mas não é receita: fica neutro
        <Valor valor={compra.valor} tom={compra.tipo === 'ESTORNO' ? 'neutro' : 'despesa'} />
      }
    />
  );
}
