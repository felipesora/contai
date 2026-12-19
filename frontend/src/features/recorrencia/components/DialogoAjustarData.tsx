import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Campo } from '@/components/form/Campo';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import type { Previsto } from '@/features/recorrencia/api/previstos';
import { useAjustarData } from '@/features/recorrencia/hooks/usePrevistos';
import {
  esquemaAjustarData,
  type FormAjustarData,
} from '@/features/recorrencia/lib/esquemasPrevisto';
import { limitesDoAjuste } from '@/features/recorrencia/lib/previstos';
import { mensagemErro } from '@/lib/errosApi';
import { formatarMes } from '@/lib/mes';

type Props = {
  previsto: Previsto;
  /** Recebe a data nova, ou null quando voltou para a data da regra. */
  aoConcluir: (data: string | null) => void;
  aoCancelar: () => void;
};

/** Muda a data só deste mês de referência; os outros meses seguem a regra. */
export function DialogoAjustarData({ previsto, aoConcluir, aoCancelar }: Props) {
  const ajustar = useAjustarData(previsto);
  const limites = limitesDoAjuste(previsto.mesReferencia);
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<FormAjustarData>({
    resolver: zodResolver(esquemaAjustarData(limites)),
    defaultValues: { data: previsto.data },
  });

  const enviar = handleSubmit((form) =>
    ajustar.mutate(form.data, { onSuccess: () => aoConcluir(form.data) }),
  );

  return (
    <DialogoConfirmacao
      titulo={`Ajustar data: ${previsto.nome}`}
      textoConfirmar="Salvar data"
      confirmando={ajustar.isPending}
      erro={ajustar.isError ? mensagemErro(ajustar.error) : undefined}
      aoConfirmar={enviar}
      aoCancelar={aoCancelar}
    >
      <form noValidate className="flex flex-col gap-4 text-texto" onSubmit={enviar}>
        <p className="text-sm text-texto-suave">
          Só a de {formatarMes(previsto.mesReferencia)} muda. Os outros meses seguem a regra.
        </p>
        <Campo
          rotulo="Nova data"
          type="date"
          min={limites.min}
          max={limites.max}
          erro={errors.data?.message}
          {...register('data')}
        />
        {previsto.dataAjustada && (
          <button
            type="button"
            className="self-start text-sm font-semibold text-marca underline underline-offset-4"
            disabled={ajustar.isPending}
            onClick={() => ajustar.mutate(null, { onSuccess: () => aoConcluir(null) })}
          >
            Voltar para a data da regra
          </button>
        )}
      </form>
    </DialogoConfirmacao>
  );
}
