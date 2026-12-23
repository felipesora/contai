import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ApiError } from '@/api/client';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import type { Investimento } from '@/features/investimento/api/investimentos';
import {
  useArquivarInvestimento,
  useExcluirInvestimento,
} from '@/features/investimento/hooks/useInvestimentos';
import { useAviso } from '@/hooks/useAviso';
import { mensagemErro } from '@/lib/errosApi';

type Props = {
  produto: Investimento;
  dialogo: 'excluir' | 'arquivar';
  /** Antes de recarregar, para a tela não mostrar um produto que saiu dela. */
  aoSair: () => void;
  aoTrocar: (dialogo: 'arquivar') => void;
  aoFechar: () => void;
};

/**
 * Excluir e arquivar tiram a pessoa da tela. Com movimentações, a API recusa excluir (422), e o diálogo troca para o de
 * arquivar, com o motivo que veio dela.
 */
export function DialogosDeSaida({ produto, dialogo, aoSair, aoTrocar, aoFechar }: Props) {
  const navigate = useNavigate();
  const avisar = useAviso();
  const sairCom = (aviso: string) => {
    avisar(aviso);
    aoSair();
    navigate('/investimentos', { replace: true });
  };
  const excluir = useExcluirInvestimento(produto.id, () =>
    sairCom(`Produto ${produto.nome} excluído.`),
  );
  const arquivar = useArquivarInvestimento(produto.id, () =>
    sairCom(`Produto ${produto.nome} arquivado.`),
  );
  const [motivoDaRecusa, setMotivoDaRecusa] = useState<string | null>(null);

  if (dialogo === 'excluir') {
    return (
      <DialogoConfirmacao
        titulo="Excluir produto"
        textoConfirmar="Excluir produto"
        perigo
        confirmando={excluir.isPending}
        erro={excluir.isError ? mensagemErro(excluir.error) : undefined}
        aoConfirmar={() =>
          excluir.mutate(undefined, {
            onError: (erro) => {
              if (erro instanceof ApiError && erro.status === 422) {
                excluir.reset();
                setMotivoDaRecusa(mensagemErro(erro));
                aoTrocar('arquivar');
              }
            },
          })
        }
        aoCancelar={aoFechar}
      >
        {produto.nome} será excluído, com os valores informados. Isso não dá para desfazer.
      </DialogoConfirmacao>
    );
  }

  return (
    <DialogoConfirmacao
      titulo="Arquivar produto"
      textoConfirmar="Arquivar produto"
      perigo
      confirmando={arquivar.isPending}
      erro={arquivar.isError ? mensagemErro(arquivar.error) : undefined}
      aoConfirmar={() => arquivar.mutate(undefined)}
      aoCancelar={aoFechar}
    >
      {motivoDaRecusa && <p className="mb-2">{motivoDaRecusa}</p>}
      <p>
        {produto.nome} sai da lista e do total investido. O histórico continua em Investimentos ›
        Produtos arquivados, onde dá para desarquivar.
      </p>
    </DialogoConfirmacao>
  );
}
