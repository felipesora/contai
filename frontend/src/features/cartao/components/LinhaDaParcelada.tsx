import { Link } from 'react-router-dom';
import { IconeCategoria } from '@/components/ui/IconeCategoria';
import { LinhaDeLista } from '@/components/ui/LinhaDeLista';
import { Valor } from '@/components/ui/Valor';
import type { Parcelada } from '@/features/cartao/api/faturas';
import { textoDoQueFalta, tituloDoItem } from '@/features/cartao/lib/textosFatura';
import { negar } from '@/lib/dinheiro';
import { formatarMes } from '@/lib/mes';
import { estadoDeVolta } from '@/lib/voltarPara';

type Props = { cartaoId: string; compra: Parcelada };

/** Leva à fatura da próxima parcela, onde a compra pode ser editada, excluída ou estornada. */
export function LinhaDaParcelada({ cartaoId, compra }: Props) {
  return (
    <LinhaDeLista
      icone={<IconeCategoria nome={compra.categoria?.nome ?? null} />}
      titulo={
        // O after cobre a linha inteira: dá para clicar em qualquer ponto dela
        <Link
          to={`/cartoes/${cartaoId}?fatura=${compra.proximaFatura}`}
          state={estadoDeVolta('parceladas')}
          className="outline-none after:absolute after:inset-0 hover:after:bg-texto/5 focus-visible:after:outline-2 focus-visible:after:-outline-offset-2 focus-visible:after:outline-marca"
        >
          {tituloDoItem({ tipo: 'COMPRA', descricao: compra.descricao })}
        </Link>
      }
      detalhe={compra.categoria?.nome ?? 'Sem categoria'}
      valor={<Valor valor={negar(compra.valorRestante)} neutro />}
      // No rodapé, e não no detalhe: no celular, o valor ao lado deixaria o texto espremido
      rodape={
        <div className="text-sm text-texto-suave">
          <p>{textoDoQueFalta(compra)}</p>
          <p>Termina em {formatarMes(compra.ultimaFatura)}</p>
        </div>
      }
    />
  );
}
