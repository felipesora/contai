import { DialogoConfirmar } from '@/components/dialogos/DialogoConfirmar';
import { DialogoConfirmarNoCartao } from '@/components/dialogos/DialogoConfirmarNoCartao';
import { DialogoPagarFatura } from '@/components/dialogos/DialogoPagarFatura';
import type { Vencimento } from '@/features/painel/api/painel';
import {
  dataSugerida,
  previstoDoVencimento,
  textoDoAviso,
} from '@/features/painel/lib/vencimentos';
import { useAviso } from '@/hooks/useAviso';

type Props = {
  vencimento: Vencimento;
  /** Só depois de confirmar ou pagar, no lugar do `aoFechar`. O aviso de sucesso já sai daqui. */
  aoConcluir: () => void;
  aoFechar: () => void;
};

/** O diálogo do botão de um vencimento: os mesmos de Recorrências e Cartões, que recarregam o painel ao terminar. */
export function DialogoDoVencimento({ vencimento, aoConcluir, aoFechar }: Props) {
  const avisar = useAviso();
  const concluir = () => {
    aoConcluir();
    avisar(textoDoAviso(vencimento));
  };
  if (vencimento.acao === 'PAGAR' && vencimento.cartao) {
    return (
      <DialogoPagarFatura
        cartao={{ ...vencimento.cartao, conta: vencimento.conta }}
        fatura={{
          mesReferencia: vencimento.mesReferencia,
          vencimento: vencimento.data,
          total: vencimento.valor,
        }}
        aoConcluir={concluir}
        aoFechar={aoFechar}
      />
    );
  }
  if (vencimento.acao !== 'CONFIRMAR' || !vencimento.recorrenciaId) return null;
  const previsto = previstoDoVencimento({ ...vencimento, recorrenciaId: vencimento.recorrenciaId });
  const DialogoDeConfirmar = previsto.cartao ? DialogoConfirmarNoCartao : DialogoConfirmar;
  return (
    <DialogoDeConfirmar
      previsto={previsto}
      dataSugerida={dataSugerida(vencimento)}
      aoConcluir={concluir}
      aoCancelar={aoFechar}
    />
  );
}
