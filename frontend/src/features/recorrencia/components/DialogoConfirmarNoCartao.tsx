import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { AvisoReferencia } from '@/components/ui/AvisoReferencia';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import type { Previsto } from '@/features/recorrencia/api/previstos';
import { useConfirmarNoCartao } from '@/features/recorrencia/hooks/usePrevistos';
import {
  esquemaConfirmarNoCartao,
  type FormConfirmarNoCartao,
} from '@/features/recorrencia/lib/esquemaConfirmarNoCartao';
import { dataSugeridaParaConfirmar, textoConfirmar } from '@/features/recorrencia/lib/previstos';
import { useCartoes } from '@/hooks/useCartoes';
import { useFaturaDaCompra } from '@/hooks/useFaturaDaCompra';
import { hojeIso } from '@/lib/datas';
import { recebeCompras, textoDoDestino, textoQueNaoRecebe } from '@/lib/destinoDaCompra';
import { lerValorDigitado, negar, valorParaDigitar } from '@/lib/dinheiro';
import { mensagemErro } from '@/lib/errosApi';
import { dataAteHoje } from '@/lib/esquemasDeCampo';
import { opcoesDeCartao } from '@/lib/opcoesDeCartao';

type Props = {
  previsto: Previsto;
  /** Recebe a data da compra criada. */
  aoConcluir: (data: string) => void;
  aoCancelar: () => void;
};

/** Cria a compra do previsto, à vista e na fatura da data. Valor, data e cartão podem ser corrigidos. */
export function DialogoConfirmarNoCartao({ previsto, aoConcluir, aoCancelar }: Props) {
  const confirmar = useConfirmarNoCartao(previsto);
  const cartoes = useCartoes();
  // A API recusa compra em cartão arquivado: o campo vem vazio para a pessoa escolher outro
  const arquivado = previsto.cartao?.arquivado ?? false;
  const cartaoInicial = arquivado ? null : previsto.cartao;
  const {
    register,
    handleSubmit,
    control,
    formState: { errors },
  } = useForm<FormConfirmarNoCartao>({
    resolver: zodResolver(esquemaConfirmarNoCartao),
    defaultValues: {
      // A pessoa vê o valor positivo; no cartão é sempre despesa
      valor: valorParaDigitar(previsto.valor),
      data: dataSugeridaParaConfirmar(previsto),
      cartaoId: cartaoInicial?.id ?? '',
    },
  });
  const [data, cartaoId] = useWatch({ control, name: ['data', 'cartaoId'] });
  const destino = useFaturaDaCompra(cartaoId, dataAteHoje.safeParse(data).success ? data : null);

  const enviar = handleSubmit((form) =>
    confirmar.mutate(
      {
        valor: negar(lerValorDigitado(form.valor)!),
        data: form.data,
        cartaoId: form.cartaoId,
      },
      { onSuccess: () => aoConcluir(form.data) },
    ),
  );

  const texto = textoConfirmar(previsto);
  return (
    <DialogoConfirmacao
      titulo={`${texto}: ${previsto.nome}`}
      textoConfirmar={texto}
      confirmando={confirmar.isPending}
      erro={confirmar.isError ? mensagemErro(confirmar.error) : undefined}
      aoConfirmar={enviar}
      aoCancelar={aoCancelar}
    >
      <form noValidate className="flex flex-col gap-4 text-texto" onSubmit={enviar}>
        <p className="text-sm text-texto-suave">
          Confirmar cria uma compra na fatura. O saldo só muda quando você pagar.
        </p>
        <Campo
          rotulo="Valor"
          inputMode="decimal"
          erro={errors.valor?.message}
          {...register('valor')}
        />
        <CampoSelecao
          rotulo="Cartão"
          opcoes={opcoesDeCartao(cartoes.data, cartaoInicial)}
          dica={
            arquivado
              ? `O cartão ${previsto.cartao?.nome} está arquivado. Escolha outro.`
              : cartoes.isError
                ? 'Não foi possível carregar os outros cartões.'
                : undefined
          }
          erro={errors.cartaoId?.message}
          {...register('cartaoId')}
        />
        <Campo
          rotulo="Data"
          type="date"
          max={hojeIso()}
          erro={errors.data?.message}
          {...register('data')}
        />
        {destino.data &&
          (recebeCompras(destino.data) ? (
            <p role="status" className="rounded-campo bg-marca/10 p-3 text-sm text-marca">
              {textoDoDestino(destino.data.sugerida)}
            </p>
          ) : (
            <AvisoReferencia>
              {textoQueNaoRecebe(destino.data.sugerida)} Confira a data.
            </AvisoReferencia>
          ))}
      </form>
    </DialogoConfirmacao>
  );
}
