import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import { Valor } from '@/components/ui/Valor';
import {
  useExcluirLancamento,
  useExcluirTransferencia,
} from '@/features/conta/hooks/useContasEscrita';
import type { ValorApi } from '@/lib/dinheiro';
import { mensagemErro } from '@/lib/errosApi';
import { formatarData } from '@/lib/formatadores';

/** O que excluir: uma receita ou despesa, ou as duas linhas de uma transferência. */
export type Exclusao =
  | { tipo: 'lancamento'; lancamentoId: string; aviso?: string }
  | {
      tipo: 'transferencia';
      transferenciaId: string;
      /** Diz de quais contas ela sai; o texto muda entre o extrato e a tela Lançamentos. */
      aviso: string;
    };

type Props = {
  titulo: string;
  valor: ValorApi;
  data: string;
  exclusao: Exclusao;
  aoFechar: () => void;
};

/** Confirmação de excluir, usada no extrato da conta e na tela Lançamentos. */
export function DialogoExcluirLancamento({ titulo, valor, data, exclusao, aoFechar }: Props) {
  const excluirLancamento = useExcluirLancamento();
  const excluirTransferencia = useExcluirTransferencia();
  const ehTransferencia = exclusao.tipo === 'transferencia';
  const excluir = ehTransferencia ? excluirTransferencia : excluirLancamento;

  return (
    <DialogoConfirmacao
      titulo={ehTransferencia ? 'Excluir transferência' : 'Excluir lançamento'}
      textoConfirmar="Excluir"
      perigo
      confirmando={excluir.isPending}
      erro={excluir.isError ? mensagemErro(excluir.error) : undefined}
      aoConfirmar={() =>
        excluir.mutate(ehTransferencia ? exclusao.transferenciaId : exclusao.lancamentoId, {
          onSuccess: aoFechar,
        })
      }
      aoCancelar={aoFechar}
    >
      <p className="font-semibold text-texto">{titulo}</p>
      <p>
        <Valor valor={valor} neutro /> · {formatarData(data)}
      </p>
      {exclusao.aviso && <p className="mt-2">{exclusao.aviso}</p>}
    </DialogoConfirmacao>
  );
}
