import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import type { z } from 'zod';
import { Campo } from '@/components/form/Campo';
import { AvisoReferencia } from '@/components/ui/AvisoReferencia';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import { Nota } from '@/components/ui/Nota';
import { Valor } from '@/components/ui/Valor';
import type {
  InvestimentoDetalhado,
  ItemDoHistorico,
} from '@/features/investimento/api/investimentos';
import { Variacao } from '@/features/investimento/components/Variacao';
import { useSalvarValor } from '@/features/investimento/hooks/useInvestimentos';
import { esquemaValorInformado } from '@/features/investimento/lib/esquemasInvestimento';
import { previaDoValor } from '@/features/investimento/lib/previas';
import { useAviso } from '@/hooks/useAviso';
import { hojeIso } from '@/lib/datas';
import { lerValorDigitado, valorParaDigitar } from '@/lib/dinheiro';
import { mensagemErro } from '@/lib/errosApi';
import { limparErro } from '@/lib/limparErro';

type Props = {
  produto: InvestimentoDetalhado;
  /** O valor a corrigir; sem ele, informa um novo. */
  item?: ItemDoHistorico;
  /** Recebe a data salva. */
  aoConcluir: (data: string) => void;
  aoCancelar: () => void;
};

/** Quanto o produto vale num dia. */
export function DialogoValor({ produto, item, aoConcluir, aoCancelar }: Props) {
  const avisar = useAviso();
  const salvar = useSalvarValor(produto.id, item?.id);
  const {
    register,
    handleSubmit,
    control,
    formState: { errors },
  } = useForm<z.infer<typeof esquemaValorInformado>>({
    resolver: zodResolver(esquemaValorInformado),
    defaultValues: {
      valor: item ? valorParaDigitar(item.valor) : '',
      data: item?.data ?? hojeIso(),
    },
  });
  const [digitado, data] = useWatch({ control, name: ['valor', 'data'] });
  const valor = lerValorDigitado(digitado);
  // Some ao salvar: o produto recarrega antes de o diálogo fechar, e a diferença viraria zero
  const previa =
    !item && !salvar.isPending && valor !== null && data
      ? previaDoValor(produto, valor, data)
      : null;

  const enviar = handleSubmit((form) =>
    salvar.mutate(
      { valor: lerValorDigitado(form.valor)!, data: form.data },
      {
        onSuccess: () => {
          avisar(item ? 'Valor alterado.' : 'Valor atualizado.');
          aoConcluir(form.data);
        },
      },
    ),
  );

  return (
    <DialogoConfirmacao
      titulo={item ? 'Editar valor informado' : 'Atualizar valor'}
      textoConfirmar={item ? 'Salvar' : 'Salvar valor'}
      confirmando={salvar.isPending}
      erro={salvar.isError ? mensagemErro(salvar.error) : undefined}
      aoConfirmar={enviar}
      aoCancelar={aoCancelar}
    >
      <form
        noValidate
        className="flex flex-col gap-4 text-texto"
        onSubmit={enviar}
        onChange={limparErro(salvar)}
      >
        <div className="space-y-1 text-sm text-texto-suave">
          <p>
            Copie do app do banco o <strong>valor líquido</strong> de {produto.nome}, já sem o
            imposto.
          </p>
          {!item && (
            <p>
              Hoje no ContAI: <Valor valor={produto.valorAtual} neutro className="font-semibold" />
            </p>
          )}
        </div>
        <Campo
          rotulo={item ? 'Valor' : 'Quanto vale?'}
          inputMode="decimal"
          placeholder="0,00"
          erro={errors.valor?.message}
          {...register('valor')}
        />
        <Campo
          rotulo="Data"
          type="date"
          max={hojeIso()}
          erro={errors.data?.message}
          {...register('data')}
        />
        {previa?.soHistorico && (
          <AvisoReferencia>
            Já existe um valor mais recente. Este entra só no histórico e não muda o valor atual.
          </AvisoReferencia>
        )}
        {previa && !previa.soHistorico && (
          <Nota>
            <Variacao valor={previa.variacao}>desde a última informação</Variacao>. Não mexe no
            saldo das contas.
          </Nota>
        )}
      </form>
    </DialogoConfirmacao>
  );
}
