import {
  DialogoEditarMovimentacao,
  type Movimentacao,
} from '@/components/dialogos/DialogoEditarMovimentacao';
import { DialogoExcluirMovimentacao } from '@/components/dialogos/DialogoExcluirMovimentacao';
import { useMes } from '@/hooks/useMes';
import { mesDaData } from '@/lib/datas';

type Props = {
  acao: 'editar' | 'excluir';
  produtoId: string;
  movimentacao: Movimentacao;
  aoFechar: () => void;
  /** Quando a linha sai do lugar onde estava, no lugar do `aoFechar`. */
  aoConcluir: () => void;
};

/** Editar ou excluir uma aplicação ou um resgate, no extrato da conta e na tela Lançamentos. */
export function DialogosDaMovimentacao({
  acao,
  produtoId,
  movimentacao,
  aoFechar,
  aoConcluir,
}: Props) {
  const { setMes } = useMes();
  if (acao === 'excluir') {
    return (
      <DialogoExcluirMovimentacao
        produtoId={produtoId}
        movimentacao={movimentacao}
        aoConcluir={aoConcluir}
        aoCancelar={aoFechar}
      />
    );
  }
  return (
    <DialogoEditarMovimentacao
      produtoId={produtoId}
      movimentacao={movimentacao}
      aoConcluir={(data) => {
        if (data === movimentacao.data) return aoFechar();
        // A data pode ter mudado de mês: a tela vai para onde o lançamento está agora
        setMes(mesDaData(data));
        aoConcluir();
      }}
      aoCancelar={aoFechar}
    />
  );
}
