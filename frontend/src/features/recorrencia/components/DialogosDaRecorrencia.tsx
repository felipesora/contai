import { useState } from 'react';
import { ApiError } from '@/api/client';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import type { Recorrencia } from '@/features/recorrencia/api/recorrencias';
import {
  useEncerrarRecorrencia,
  useExcluirRecorrencia,
} from '@/features/recorrencia/hooks/useRecorrencias';
import { opcoesDeUltimoMes, ultimoMesSugerido } from '@/features/recorrencia/lib/opcoes';
import { useAviso } from '@/hooks/useAviso';
import { mensagemErro } from '@/lib/errosApi';
import { formatarMes, mesAtual, type Mes } from '@/lib/mes';

export type Dialogo = { acao: 'excluir' | 'encerrar'; recorrencia: Recorrencia };

type Props = {
  dialogo: Dialogo;
  aoTrocar: (dialogo: Dialogo) => void;
  aoFechar: () => void;
  /** A recorrência saiu da lista. */
  aoConcluir: () => void;
};

/**
 * Excluir só funciona sem nenhum mês confirmado. Com algum, a API responde 422 e o caminho é encerrar: na
 * lista das ativas, o diálogo troca para o de encerrar, explicando por quê. A encerrada não tem para onde
 * ir, e o diálogo só mostra a mensagem da API.
 */
export function DialogosDaRecorrencia({ dialogo, aoTrocar, aoFechar, aoConcluir }: Props) {
  const { recorrencia } = dialogo;
  const avisar = useAviso();
  const excluir = useExcluirRecorrencia();
  const [temConfirmados, setTemConfirmados] = useState(false);

  if (dialogo.acao === 'encerrar') {
    return (
      <DialogoEncerrar
        recorrencia={recorrencia}
        temConfirmados={temConfirmados}
        aoFechar={aoFechar}
        aoConcluir={aoConcluir}
      />
    );
  }

  return (
    <DialogoConfirmacao
      titulo="Excluir recorrência"
      textoConfirmar="Excluir recorrência"
      perigo
      confirmando={excluir.isPending}
      erro={excluir.isError ? mensagemErro(excluir.error) : undefined}
      aoConfirmar={() =>
        excluir.mutate(recorrencia.id, {
          onSuccess: () => {
            avisar(`Recorrência ${recorrencia.nome} excluída.`);
            aoConcluir();
          },
          onError: (erro) => {
            if (!recorrencia.encerrada && erro instanceof ApiError && erro.status === 422) {
              excluir.reset();
              setTemConfirmados(true);
              aoTrocar({ acao: 'encerrar', recorrencia });
            }
          },
        })
      }
      aoCancelar={aoFechar}
    >
      A recorrência {recorrencia.nome} será excluída. Só dá para excluir uma recorrência sem nenhum
      mês confirmado.
    </DialogoConfirmacao>
  );
}

function DialogoEncerrar({
  recorrencia,
  temConfirmados,
  aoFechar,
  aoConcluir,
}: {
  recorrencia: Recorrencia;
  temConfirmados: boolean;
  aoFechar: () => void;
  aoConcluir: () => void;
}) {
  const avisar = useAviso();
  const encerrar = useEncerrarRecorrencia();
  const agora = mesAtual();
  const [ultimoMes, setUltimoMes] = useState<Mes>(ultimoMesSugerido(recorrencia.inicio, agora));

  // Com o último mês neste ou num futuro, ela continua entre as ativas até ele passar
  const jaPassou = ultimoMes < agora;

  const aoEncerrar = () => {
    if (jaPassou) {
      avisar(`Recorrência ${recorrencia.nome} encerrada.`);
      aoConcluir();
    } else {
      avisar(`Recorrência ${recorrencia.nome} vai até ${formatarMes(ultimoMes)}.`);
      aoFechar();
    }
  };

  return (
    <DialogoConfirmacao
      titulo="Encerrar recorrência"
      textoConfirmar="Encerrar recorrência"
      confirmando={encerrar.isPending}
      erro={encerrar.isError ? mensagemErro(encerrar.error) : undefined}
      aoConfirmar={() =>
        encerrar.mutate({ id: recorrencia.id, ultimoMes }, { onSuccess: aoEncerrar })
      }
      aoCancelar={aoFechar}
    >
      {temConfirmados && (
        <p className="mb-2">
          A recorrência {recorrencia.nome} já tem meses confirmados e por isso não pode ser
          excluída. Você pode encerrá-la.
        </p>
      )}
      <p className="mb-4">
        Depois do último mês, ela para de gerar previstos. Os lançamentos já confirmados continuam.
      </p>
      <CampoSelecao
        rotulo="Último mês"
        opcoes={opcoesDeUltimoMes(recorrencia.inicio, agora)}
        dica={
          jaPassou
            ? 'Ela fica em Recorrências › Recorrências encerradas.'
            : `Ela continua em Cadastradas até o fim de ${formatarMes(ultimoMes)}. Depois, vai para Recorrências encerradas.`
        }
        value={ultimoMes}
        onChange={(evento) => setUltimoMes(evento.target.value as Mes)}
      />
    </DialogoConfirmacao>
  );
}
