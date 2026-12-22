import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Campo } from '@/components/form/Campo';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import type { DadosAjustarDatas, Fatura } from '@/features/cartao/api/faturas';
import { useAjustarDatas } from '@/features/cartao/hooks/useFaturas';
import { useAviso } from '@/hooks/useAviso';
import { mensagemErro } from '@/lib/errosApi';
import { formatarMes } from '@/lib/mes';

const data = z.string().regex(/^\d{4}-\d{2}-\d{2}$/, { error: 'Informe a data.' });
const esquema = z.object({ fechamento: data, vencimento: data });

type Props = { fatura: Fatura; aoFechar: () => void };

/** Muda as datas só desta fatura; as outras seguem a regra do cartão. A ordem das datas quem confere é a API. */
export function DialogoAjustarDatas({ fatura, aoFechar }: Props) {
  const avisar = useAviso();
  const ajustar = useAjustarDatas(fatura.cartaoId, fatura.mesReferencia);
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<z.infer<typeof esquema>>({
    resolver: zodResolver(esquema),
    defaultValues: { fechamento: fatura.fechamento, vencimento: fatura.vencimento },
  });

  const salvar = (dados: DadosAjustarDatas) =>
    ajustar.mutate(dados, {
      onSuccess: () => {
        avisar('Datas da fatura alteradas.');
        aoFechar();
      },
    });

  const enviar = handleSubmit((form) =>
    salvar({
      // A data da regra que não mudou vai como null: enviada, viraria um ajuste e deixaria de seguir a regra
      fechamento:
        form.fechamento === fatura.fechamento && !fatura.fechamentoAjustado
          ? null
          : form.fechamento,
      vencimento:
        form.vencimento === fatura.vencimento && !fatura.vencimentoAjustado
          ? null
          : form.vencimento,
    }),
  );

  return (
    <DialogoConfirmacao
      titulo="Ajustar datas"
      textoConfirmar="Salvar datas"
      confirmando={ajustar.isPending}
      erro={ajustar.isError ? mensagemErro(ajustar.error) : undefined}
      aoConfirmar={enviar}
      aoCancelar={aoFechar}
    >
      <form noValidate className="flex flex-col gap-4 text-texto" onSubmit={enviar}>
        <p className="text-sm text-texto-suave">
          Só a fatura de {formatarMes(fatura.mesReferencia)} muda. Com outro fechamento, algumas
          compras podem passar para a fatura vizinha.
        </p>
        <Campo
          rotulo="Fechamento"
          type="date"
          erro={errors.fechamento?.message}
          {...register('fechamento')}
        />
        <Campo
          rotulo="Vencimento"
          type="date"
          erro={errors.vencimento?.message}
          {...register('vencimento')}
        />
        {(fatura.fechamentoAjustado || fatura.vencimentoAjustado) && (
          <button
            type="button"
            className="self-start text-sm font-semibold text-marca underline underline-offset-4"
            disabled={ajustar.isPending}
            onClick={() => salvar({ fechamento: null, vencimento: null })}
          >
            Voltar para a data da regra
          </button>
        )}
      </form>
    </DialogoConfirmacao>
  );
}
