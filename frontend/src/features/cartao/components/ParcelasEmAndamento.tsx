import {
  useFieldArray,
  type Control,
  type FieldErrors,
  type UseFormRegister,
} from 'react-hook-form';
import { Campo } from '@/components/form/Campo';
import type { FormCartao } from '@/features/cartao/lib/esquemasCartao';
import { LINK_SECUNDARIO } from '@/lib/estilos';

type Props = {
  control: Control<FormCartao>;
  register: UseFormRegister<FormCartao>;
  erros: FieldErrors<FormCartao>['parcelas'];
};

/** Só o que falta depois da fatura atual: a parcela dela já está no valor da fatura, e contaria duas vezes. */
export function ParcelasEmAndamento({ control, register, erros }: Props) {
  const { fields, append, remove } = useFieldArray({ control, name: 'parcelas' });

  return (
    <div className="flex flex-col gap-3">
      <div className="space-y-1">
        <h2 className="text-sm font-semibold">Tem compras parceladas em andamento?</h2>
        <p className="text-sm text-texto-suave">
          Opcional. Elas entram nas próximas faturas e no limite.
        </p>
      </div>

      {fields.map((campo, indice) => (
        <fieldset
          key={campo.id}
          className="flex flex-col gap-4 rounded-campo border border-borda p-4"
        >
          <legend className="px-1 text-sm font-semibold">Compra parcelada {indice + 1}</legend>
          <Campo
            rotulo="Descrição (opcional)"
            placeholder="Ex.: Geladeira"
            erro={erros?.[indice]?.descricao?.message}
            {...register(`parcelas.${indice}.descricao`)}
          />
          <Campo
            rotulo="Valor da parcela"
            inputMode="decimal"
            placeholder="0,00"
            erro={erros?.[indice]?.valor?.message}
            {...register(`parcelas.${indice}.valor`)}
          />
          <Campo
            rotulo="Quantas parcelas faltam"
            inputMode="numeric"
            placeholder="Ex.: 5"
            dica="Não conte a parcela da fatura atual: ela já está no valor da fatura."
            erro={erros?.[indice]?.faltam?.message}
            {...register(`parcelas.${indice}.faltam`)}
          />
          <button
            type="button"
            aria-label={`Remover compra parcelada ${indice + 1}`}
            className="self-start text-sm font-semibold text-erro underline"
            onClick={() => remove(indice)}
          >
            Remover
          </button>
        </fieldset>
      ))}

      <button
        type="button"
        className={`${LINK_SECUNDARIO} self-start`}
        onClick={() => append({ descricao: '', valor: '', faltam: '' })}
      >
        Adicionar compra parcelada
      </button>
    </div>
  );
}
