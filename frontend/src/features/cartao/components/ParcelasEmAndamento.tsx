import {
  useFieldArray,
  useWatch,
  type Control,
  type FieldErrors,
  type UseFormRegister,
} from 'react-hook-form';
import { CamposDaParcelada } from '@/features/cartao/components/CamposDaParcelada';
import { ResumoDaParcelada } from '@/features/cartao/components/ResumoDaParcelada';
import type { FormCartao } from '@/features/cartao/lib/esquemasCartao';
import { PARCELADA_VAZIA, type FaturaAtual } from '@/features/cartao/lib/esquemasParcelada';
import { LINK_SECUNDARIO } from '@/lib/estilos';

type Props = {
  control: Control<FormCartao>;
  register: UseFormRegister<FormCartao>;
  erros: FieldErrors<FormCartao>['parcelas'];
  /** Null sem as datas das faturas: sem elas, não dá para saber onde as parcelas começam. */
  atual: FaturaAtual | null;
};

/** As compras que a pessoa já estava pagando quando cadastrou o cartão. */
export function ParcelasEmAndamento({ control, register, erros, atual }: Props) {
  const { fields, append, remove } = useFieldArray({ control, name: 'parcelas' });
  const valores = useWatch({ control, name: 'parcelas' });
  const erroDaLista = erros?.root?.message ?? erros?.message;

  return (
    <div className="flex flex-col gap-3">
      <div className="space-y-1">
        <h2 className="text-sm font-semibold">Tem compras parceladas em andamento?</h2>
        <p className="text-sm text-texto-suave">
          Opcional. O app calcula as parcelas que faltam e põe nas faturas.
        </p>
      </div>

      {fields.map((campo, indice) => (
        <fieldset
          key={campo.id}
          className="flex flex-col gap-4 rounded-campo border border-borda p-4"
        >
          <legend className="px-1 text-sm font-semibold">Compra parcelada {indice + 1}</legend>
          <CamposDaParcelada
            registrar={(nome) => register(`parcelas.${indice}.${nome}`)}
            erros={erros?.[indice]}
            valores={valores[indice] ?? PARCELADA_VAZIA}
            atual={atual}
          />
          {atual && valores[indice] && (
            <ResumoDaParcelada valores={valores[indice]} atual={atual} />
          )}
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

      {erroDaLista && (
        <p role="alert" className="text-sm text-erro">
          {erroDaLista}
        </p>
      )}
      {atual ? (
        <button
          type="button"
          className={`${LINK_SECUNDARIO} self-start`}
          onClick={() => append(PARCELADA_VAZIA)}
        >
          Adicionar compra parcelada
        </button>
      ) : (
        <p className="text-sm text-texto-suave">
          Para adicionar, o app precisa das datas das faturas: preencha quando o cartão fecha e
          vence.
        </p>
      )}
    </div>
  );
}
