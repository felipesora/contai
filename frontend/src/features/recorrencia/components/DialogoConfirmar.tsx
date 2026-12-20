import { DialogoMovimento } from '@/components/form/DialogoMovimento';
import type { Previsto } from '@/features/recorrencia/api/previstos';
import { useConfirmarPrevisto } from '@/features/recorrencia/hooks/usePrevistos';
import { dataSugeridaParaConfirmar, textoConfirmar } from '@/features/recorrencia/lib/previstos';
import { mensagemErro } from '@/lib/errosApi';

type Props = {
  previsto: Previsto;
  /** Recebe a data do lançamento criado. */
  aoConcluir: (data: string) => void;
  aoCancelar: () => void;
};

/** Cria a receita ou despesa do previsto. Valor, data e conta vêm preenchidos e podem ser corrigidos. */
export function DialogoConfirmar({ previsto, aoConcluir, aoCancelar }: Props) {
  const confirmar = useConfirmarPrevisto(previsto);
  return (
    <DialogoMovimento
      titulo={`${textoConfirmar(previsto.tipo)}: ${previsto.nome}`}
      textoConfirmar={textoConfirmar(previsto.tipo)}
      tipo={previsto.tipo}
      valor={previsto.valor}
      data={dataSugeridaParaConfirmar(previsto)}
      // Null no cartão, que ainda não se confirma por esta tela
      conta={previsto.conta}
      confirmando={confirmar.isPending}
      erro={confirmar.isError ? mensagemErro(confirmar.error) : undefined}
      aoConfirmar={(dados) => confirmar.mutate(dados, { onSuccess: () => aoConcluir(dados.data) })}
      aoCancelar={aoCancelar}
    >
      <p>
        Confirmar cria {previsto.tipo === 'RECEITA' ? 'uma receita' : 'uma despesa'} na conta
        escolhida.
      </p>
    </DialogoMovimento>
  );
}
