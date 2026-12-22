import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import { Valor } from '@/components/ui/Valor';
import type { ItemDaFatura } from '@/features/cartao/api/faturas';
import { useExcluirCompra } from '@/features/cartao/hooks/useFaturas';
import { avisoDasParcelas, tituloDoItem } from '@/features/cartao/lib/textosFatura';
import { useAviso } from '@/hooks/useAviso';
import { ehNegativo, negar } from '@/lib/dinheiro';
import { mensagemErro } from '@/lib/errosApi';
import { formatarData } from '@/lib/formatadores';

type Props = {
  item: ItemDaFatura;
  aoFechar: () => void;
  /** Depois de excluir, no lugar do `aoFechar`. */
  aoExcluir: () => void;
};

export function DialogoExcluirCompra({ item, aoFechar, aoExcluir }: Props) {
  const avisar = useAviso();
  const excluir = useExcluirCompra();
  const oQue = item.tipo === 'ESTORNO' ? 'estorno' : 'compra';
  const { valorDaCompra: total } = item;
  const aviso = avisoDasParcelas(item);

  return (
    <DialogoConfirmacao
      titulo={`Excluir ${oQue}`}
      textoConfirmar="Excluir"
      perigo
      confirmando={excluir.isPending}
      erro={excluir.isError ? mensagemErro(excluir.error) : undefined}
      aoConfirmar={() =>
        excluir.mutate(item.compraId, {
          onSuccess: () => {
            avisar(oQue === 'estorno' ? 'Estorno excluído.' : 'Compra excluída.');
            aoExcluir();
          },
        })
      }
      aoCancelar={aoFechar}
    >
      <p className="font-semibold text-texto">{tituloDoItem(item)}</p>
      <p>
        <Valor valor={ehNegativo(total) ? negar(total) : total} neutro /> ·{' '}
        {formatarData(item.data)}
      </p>
      {aviso && <p className="mt-2">{aviso}</p>}
    </DialogoConfirmacao>
  );
}
