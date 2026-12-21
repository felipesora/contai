import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import type { ItemDaFatura } from '@/features/cartao/api/faturas';
import { useExcluirCompra } from '@/features/cartao/hooks/useFaturas';
import { avisoDasParcelas, tituloDoItem } from '@/features/cartao/lib/textosFatura';
import { ehNegativo, negar } from '@/lib/dinheiro';
import { mensagemErro } from '@/lib/errosApi';
import { formatarData, formatarMoeda } from '@/lib/formatadores';

type Props = { item: ItemDaFatura; aoFechar: () => void };

export function DialogoExcluirCompra({ item, aoFechar }: Props) {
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
      aoConfirmar={() => excluir.mutate(item.compraId, { onSuccess: aoFechar })}
      aoCancelar={aoFechar}
    >
      <p className="font-semibold text-texto">{tituloDoItem(item)}</p>
      <p>
        {formatarMoeda(ehNegativo(total) ? negar(total) : total)} · {formatarData(item.data)}
      </p>
      {aviso && <p className="mt-2">{aviso}</p>}
    </DialogoConfirmacao>
  );
}
