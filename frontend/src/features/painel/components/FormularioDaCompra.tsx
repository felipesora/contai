import { useState } from 'react';
import type { UseFormReturn } from 'react-hook-form';
import type { Cartao } from '@/api/cartoes';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { Botao } from '@/components/ui/Botao';
import { Card } from '@/components/ui/Card';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Nota } from '@/components/ui/Nota';
import { MAXIMO_DE_PARCELAS, type FormDaCompra } from '@/features/painel/lib/esquemaPossoComprar';

const OPCOES_DE_PARCELAS = Array.from({ length: MAXIMO_DE_PARCELAS }, (_, i) => ({
  valor: String(i + 1),
  rotulo: `${i + 1}x`,
}));

type Props = {
  form: UseFormReturn<FormDaCompra>;
  cartoes: Cartao[];
  avaliando: boolean;
  aoAvaliar: () => Promise<void>;
};

export function FormularioDaCompra({ form, cartoes, avaliando, aoAvaliar }: Props) {
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = form;
  const [comDetalhes, setComDetalhes] = useState(false);

  const enviar = handleSubmit(aoAvaliar, (erros) => {
    // Com a área fechada, a pessoa não veria o erro
    if (erros.valorAVista) setComDetalhes(true);
  });

  return (
    <Card como="form" noValidate onSubmit={enviar} className="space-y-4.5 p-4 sm:p-5">
      <div className="grid items-start gap-3 sm:grid-cols-[minmax(0,1fr)_auto]">
        <Campo
          rotulo="Valor da compra"
          inputMode="decimal"
          className="h-13! text-[1.375rem]! font-bold"
          erro={errors.valor?.message}
          {...register('valor', { deps: ['valorAVista'] })}
        />
        {/* A margem é a altura do rótulo: alinhado embaixo, o botão desceria com o erro do campo */}
        <Botao
          type="submit"
          carregando={avaliando}
          textoCarregando="Avaliando…"
          className="h-13! px-6 sm:mt-7 sm:min-w-32"
        >
          Avaliar
        </Botao>
      </div>

      {cartoes.length > 1 && (
        <CampoSelecao
          rotulo="Cartão"
          opcoes={cartoes.map(({ id, nome }) => ({ valor: id, rotulo: nome }))}
          {...register('cartaoId')}
        />
      )}

      <details open={comDetalhes} onToggle={(e) => setComDetalhes(e.currentTarget.open)}>
        <summary className="flex min-h-11 w-fit items-center gap-2 text-sm font-semibold text-marca">
          <span aria-hidden="true">{comDetalhes ? '−' : '+'}</span>
          Tem desconto à vista ou limite de parcelas?
        </summary>
        <div className="grid items-start gap-4 pt-1.5 sm:grid-cols-2">
          <Campo
            rotulo="Preço à vista, com desconto"
            inputMode="decimal"
            placeholder="Opcional"
            erro={errors.valorAVista?.message}
            {...register('valorAVista')}
          />
          <CampoSelecao
            rotulo="Parcelas sem juros, até"
            opcoes={OPCOES_DE_PARCELAS}
            {...register('parcelasMaximas')}
          />
        </div>
      </details>

      {cartoes.length === 0 && (
        <Nota>
          Cadastre um cartão para ver as parcelas.{' '}
          <LinkTexto to="/cartoes/novo">Cadastrar cartão</LinkTexto>
        </Nota>
      )}
    </Card>
  );
}
