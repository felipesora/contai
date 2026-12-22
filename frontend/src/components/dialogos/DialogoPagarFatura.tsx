import type { Cartao, FaturaResumida } from '@/api/cartoes';
import { DialogoMovimento } from '@/components/form/DialogoMovimento';
import { useAviso } from '@/hooks/useAviso';
import { usePagarFatura } from '@/hooks/usePagarFatura';
import { hojeIso } from '@/lib/datas';
import { mensagemErro } from '@/lib/errosApi';
import { formatarData } from '@/lib/formatadores';
import { formatarMes } from '@/lib/mes';
import { contaPaga } from '@/lib/pagarFatura';

type Props = {
  /** `conta` é a que costuma pagar. Null: a pessoa escolhe. */
  cartao: Pick<Cartao, 'id' | 'nome'> & { conta: Cartao['conta'] | null };
  fatura: Pick<FaturaResumida, 'mesReferencia' | 'vencimento' | 'total'> & {
    /** Sem ele, a data mínima fica por conta da API. */
    fechamento?: string;
  };
  aoFechar: () => void;
  /** Depois de pagar, no lugar do `aoFechar`: serve para levar o foco, porque o botão de pagar some. */
  aoPagar?: () => void;
};

/** Tira o total da fatura da conta. Para pagar outro valor, o caminho é corrigir as compras (ADR 0027). */
export function DialogoPagarFatura({ cartao, fatura, aoFechar, aoPagar = aoFechar }: Props) {
  const avisar = useAviso();
  const pagar = usePagarFatura(cartao.id, fatura.mesReferencia);
  return (
    <DialogoMovimento
      titulo={`Pagar fatura: ${cartao.nome}`}
      textoConfirmar="Pagar fatura"
      tipo="DESPESA"
      valor={fatura.total}
      valorFixo
      data={hojeIso()}
      dataMinima={
        fatura.fechamento
          ? {
              data: fatura.fechamento,
              mensagem: `O pagamento não pode ser antes do fechamento, em ${formatarData(fatura.fechamento)}.`,
            }
          : undefined
      }
      conta={cartao.conta}
      contaServe={contaPaga}
      confirmando={pagar.isPending}
      erro={pagar.isError ? mensagemErro(pagar.error) : undefined}
      // O total que a pessoa está vendo vai junto: se ele mudou, a API recusa
      aoConfirmar={({ valor, ...dados }) =>
        pagar.mutate(
          { ...dados, total: valor },
          {
            onSuccess: () => {
              avisar(`Fatura de ${formatarMes(fatura.mesReferencia)} paga.`);
              aoPagar();
            },
          },
        )
      }
      aoCancelar={aoFechar}
    >
      <p>
        Fatura de {formatarMes(fatura.mesReferencia)}, com vencimento em{' '}
        {formatarData(fatura.vencimento)}.
      </p>
      <p>Se o total não bate com o do banco, corrija as compras antes de pagar.</p>
    </DialogoMovimento>
  );
}
