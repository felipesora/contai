import type { Movimentacao } from '@/components/dialogos/DialogoEditarMovimentacao';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import { Valor } from '@/components/ui/Valor';
import { useAviso } from '@/hooks/useAviso';
import { useExcluirMovimentacao } from '@/hooks/useMovimentacoes';
import { mensagemErro } from '@/lib/errosApi';
import { formatarData } from '@/lib/formatadores';

type Props = {
  produtoId: string;
  movimentacao: Movimentacao;
  aoConcluir: () => void;
  aoCancelar: () => void;
};

export function DialogoExcluirMovimentacao({
  produtoId,
  movimentacao,
  aoConcluir,
  aoCancelar,
}: Props) {
  const avisar = useAviso();
  const excluir = useExcluirMovimentacao(produtoId, movimentacao.transferenciaId);
  const aplicacao = movimentacao.tipo === 'APLICACAO';
  return (
    <DialogoConfirmacao
      titulo={aplicacao ? 'Excluir aplicação' : 'Excluir resgate'}
      textoConfirmar="Excluir"
      perigo
      confirmando={excluir.isPending}
      erro={excluir.isError ? mensagemErro(excluir.error) : undefined}
      aoConfirmar={() =>
        excluir.mutate(undefined, {
          onSuccess: () => {
            avisar(aplicacao ? 'Aplicação excluída.' : 'Resgate excluído.');
            aoConcluir();
          },
        })
      }
      aoCancelar={aoCancelar}
    >
      <p className="font-semibold text-texto">
        <Valor valor={movimentacao.valor} neutro /> · {formatarData(movimentacao.data)}
      </p>
      <p className="mt-2">
        {aplicacao ? 'A aplicação' : 'O resgate'} sai de{' '}
        {movimentacao.nomeDoProduto ?? 'um produto'} e da conta
        {movimentacao.conta && ` ${movimentacao.conta.nome}`}, e os dois são recalculados.
      </p>
    </DialogoConfirmacao>
  );
}
