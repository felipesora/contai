import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import { Valor } from '@/components/ui/Valor';
import type { ItemDoHistorico } from '@/features/investimento/api/investimentos';
import { useExcluirRegistro } from '@/features/investimento/hooks/useInvestimentos';
import { useAviso } from '@/hooks/useAviso';
import { mensagemErro } from '@/lib/errosApi';
import { formatarData } from '@/lib/formatadores';

type Props = {
  produtoId: string;
  item: ItemDoHistorico;
  aoConcluir: () => void;
  aoCancelar: () => void;
};

/** Para o que não é transferência: o valor informado e a receita ou despesa antiga. */
export function DialogoExcluirRegistro({ produtoId, item, aoConcluir, aoCancelar }: Props) {
  const avisar = useAviso();
  const excluir = useExcluirRegistro(produtoId, item);
  const ehValor = item.tipo === 'VALOR';
  return (
    <DialogoConfirmacao
      titulo={ehValor ? 'Excluir valor informado' : 'Excluir lançamento'}
      textoConfirmar="Excluir"
      perigo
      confirmando={excluir.isPending}
      erro={excluir.isError ? mensagemErro(excluir.error) : undefined}
      aoConfirmar={() =>
        excluir.mutate(undefined, {
          onSuccess: () => {
            avisar(ehValor ? 'Valor excluído.' : 'Lançamento excluído.');
            aoConcluir();
          },
        })
      }
      aoCancelar={aoCancelar}
    >
      <p className="font-semibold text-texto">
        <Valor valor={item.valor} neutro /> · {formatarData(item.data)}
      </p>
      <p className="mt-2">
        {ehValor
          ? 'O valor atual e o rendimento são recalculados sem ele.'
          : 'O valor atual do produto é recalculado sem ele.'}
      </p>
    </DialogoConfirmacao>
  );
}
