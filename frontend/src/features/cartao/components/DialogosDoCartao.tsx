import { useState } from 'react';
import type { Cartao } from '@/api/cartoes';
import { ApiError } from '@/api/client';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import { useArquivarCartao, useExcluirCartao } from '@/features/cartao/hooks/useCartoesEscrita';
import { useAviso } from '@/hooks/useAviso';
import { mensagemErro } from '@/lib/errosApi';

export type Dialogo = { acao: 'excluir' | 'arquivar'; cartao: Cartao };

type Props = {
  dialogo: Dialogo;
  aoTrocar: (dialogo: Dialogo) => void;
  aoFechar: () => void;
  /** O cartão saiu da lista. */
  aoConcluir: () => void;
};

/**
 * Excluir só funciona sem compras e sem recorrência que use o cartão. Com alguma, a API responde 422, e o diálogo
 * troca para o de arquivar, com o motivo que ela deu.
 */
export function DialogosDoCartao({ dialogo, aoTrocar, aoFechar, aoConcluir }: Props) {
  const avisar = useAviso();
  const { cartao } = dialogo;
  const excluir = useExcluirCartao();
  const arquivar = useArquivarCartao();
  const [recusa, setRecusa] = useState<string | null>(null);

  const concluir = (oQueHouve: string) => {
    avisar(`Cartão ${cartao.nome} ${oQueHouve}.`);
    aoConcluir();
  };

  if (dialogo.acao === 'excluir') {
    return (
      <DialogoConfirmacao
        titulo="Excluir cartão"
        textoConfirmar="Excluir cartão"
        perigo
        confirmando={excluir.isPending}
        erro={excluir.isError ? mensagemErro(excluir.error) : undefined}
        aoConfirmar={() =>
          excluir.mutate(cartao.id, {
            onSuccess: () => concluir('excluído'),
            onError: (erro) => {
              if (erro instanceof ApiError && erro.status === 422) {
                excluir.reset();
                setRecusa(mensagemErro(erro));
                aoTrocar({ acao: 'arquivar', cartao });
              }
            },
          })
        }
        aoCancelar={aoFechar}
      >
        O cartão {cartao.nome} será excluído. Só dá para excluir um cartão sem compras e que nenhuma
        recorrência usa.
      </DialogoConfirmacao>
    );
  }

  return (
    <DialogoConfirmacao
      titulo="Arquivar cartão"
      textoConfirmar="Arquivar cartão"
      confirmando={arquivar.isPending}
      erro={arquivar.isError ? mensagemErro(arquivar.error) : undefined}
      aoConfirmar={() => arquivar.mutate(cartao.id, { onSuccess: () => concluir('arquivado') })}
      aoCancelar={aoFechar}
    >
      {recusa && <p className="mb-2">{recusa}</p>}
      <p>
        Ao arquivar, o cartão {cartao.nome} sai da lista e não recebe mais compras. O histórico
        continua, e ele fica em Cartões › Cartões arquivados.
      </p>
    </DialogoConfirmacao>
  );
}
