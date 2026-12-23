import { DialogoMovimento } from '@/components/form/DialogoMovimento';
import type { PrevistoAConfirmar } from '@/api/previstos';
import { useConfirmarPrevisto } from '@/hooks/useConfirmarPrevisto';
import { textoConfirmar } from '@/lib/confirmarPrevisto';
import { ehContaComum } from '@/lib/contaComum';
import { mensagemErro } from '@/lib/errosApi';

type Props = {
  previsto: PrevistoAConfirmar;
  /** A data prevista ou, se ela ainda não chegou, hoje: lançamento não pode ter data futura (ADR 0022). */
  dataSugerida: string;
  /** Recebe a data do lançamento criado. */
  aoConcluir: (data: string) => void;
  aoCancelar: () => void;
};

/** Cria a receita ou despesa do previsto. Valor, data e conta vêm preenchidos e podem ser corrigidos. */
export function DialogoConfirmar({ previsto, dataSugerida, aoConcluir, aoCancelar }: Props) {
  const confirmar = useConfirmarPrevisto(previsto);
  return (
    <DialogoMovimento
      titulo={`${textoConfirmar(previsto)}: ${previsto.nome}`}
      textoConfirmar={textoConfirmar(previsto)}
      tipo={previsto.tipo}
      valor={previsto.valor}
      data={dataSugerida}
      conta={previsto.conta}
      contaServe={ehContaComum}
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
