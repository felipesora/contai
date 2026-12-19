import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { GrupoOpcoes } from '@/components/form/GrupoOpcoes';
import { AvisoReferencia } from '@/components/ui/AvisoReferencia';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import type { Previsto } from '@/features/recorrencia/api/previstos';
import { useConfirmarPrevisto } from '@/features/recorrencia/hooks/usePrevistos';
import { esquemaConfirmar, type FormConfirmar } from '@/features/recorrencia/lib/esquemasPrevisto';
import { dataSugeridaParaConfirmar, textoConfirmar } from '@/features/recorrencia/lib/previstos';
import { useContas } from '@/hooks/useContas';
import { hojeIso } from '@/lib/datas';
import { lerValorDigitado, negar, valorParaDigitar } from '@/lib/dinheiro';
import { mensagemErro } from '@/lib/errosApi';
import {
  AVISO_LANCAMENTO_ANTERIOR,
  perguntaMesmoDia,
  posicaoNaReferencia,
} from '@/lib/referenciaDaConta';

const OPCOES_SIM_NAO = [
  { valor: 'nao', rotulo: 'Não' },
  { valor: 'sim', rotulo: 'Sim' },
];

type Props = {
  previsto: Previsto;
  /** Recebe a data do lançamento criado. */
  aoConcluir: (data: string) => void;
  aoCancelar: () => void;
};

/**
 * Cria a receita ou despesa do previsto. Valor, data e conta vêm preenchidos e podem ser corrigidos; a
 * pergunta do saldo e o aviso de data anterior seguem as regras do formulário de lançamento (ADR 0022).
 */
export function DialogoConfirmar({ previsto, aoConcluir, aoCancelar }: Props) {
  const confirmar = useConfirmarPrevisto(previsto);
  const contas = useContas();
  const contaArquivada = previsto.conta.arquivada;
  const {
    register,
    handleSubmit,
    control,
    formState: { errors },
  } = useForm<FormConfirmar>({
    resolver: zodResolver(esquemaConfirmar),
    defaultValues: {
      // A pessoa vê o valor positivo; o sinal vem do tipo
      valor: valorParaDigitar(previsto.valor),
      data: dataSugeridaParaConfirmar(previsto),
      // A API recusa lançar em conta arquivada: o campo vem vazio para a pessoa escolher outra
      contaId: contaArquivada ? '' : previsto.conta.id,
      jaEstavaNoSaldo: 'nao',
    },
  });

  const [data, contaId] = useWatch({ control, name: ['data', 'contaId'] });
  const contaEscolhida = contas.data?.find((c) => c.id === contaId);
  const posicao =
    data && contaEscolhida ? posicaoNaReferencia(data, contaEscolhida.dataReferencia) : 'depois';

  const enviar = handleSubmit((form) => {
    const valor = lerValorDigitado(form.valor)!;
    confirmar.mutate(
      {
        valor: previsto.tipo === 'DESPESA' ? negar(valor) : valor,
        data: form.data,
        contaId: form.contaId,
        incluidoNoSaldoInicial: posicao === 'mesmoDia' && form.jaEstavaNoSaldo === 'sim',
      },
      { onSuccess: () => aoConcluir(form.data) },
    );
  });

  const opcoesConta = [
    ...(contaArquivada ? [{ valor: '', rotulo: 'Escolha a conta' }] : []),
    ...(contas.data ?? []).map((c) => ({ valor: c.id, rotulo: c.nome })),
  ];
  // Antes de a lista chegar, a conta do previsto já precisa estar nas opções para vir escolhida
  if (!contaArquivada && !opcoesConta.some((o) => o.valor === previsto.conta.id)) {
    opcoesConta.push({ valor: previsto.conta.id, rotulo: previsto.conta.nome });
  }

  return (
    <DialogoConfirmacao
      titulo={`${textoConfirmar(previsto.tipo)}: ${previsto.nome}`}
      textoConfirmar={textoConfirmar(previsto.tipo)}
      confirmando={confirmar.isPending}
      erro={confirmar.isError ? mensagemErro(confirmar.error) : undefined}
      aoConfirmar={enviar}
      aoCancelar={aoCancelar}
    >
      <form noValidate className="flex flex-col gap-4 text-texto" onSubmit={enviar}>
        <p className="text-sm text-texto-suave">
          Confirmar cria {previsto.tipo === 'RECEITA' ? 'uma receita' : 'uma despesa'} e só então o
          saldo muda.
        </p>
        <Campo
          rotulo="Valor"
          inputMode="decimal"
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
        <CampoSelecao
          rotulo="Conta"
          opcoes={opcoesConta}
          dica={
            contaArquivada
              ? `A conta ${previsto.conta.nome} está arquivada. Escolha outra.`
              : contas.isError
                ? 'Não foi possível carregar as outras contas.'
                : undefined
          }
          erro={errors.contaId?.message}
          {...register('contaId')}
        />

        {posicao === 'antes' && <AvisoReferencia>{AVISO_LANCAMENTO_ANTERIOR}</AvisoReferencia>}
        {posicao === 'mesmoDia' && (
          <GrupoOpcoes
            legenda={perguntaMesmoDia(contaEscolhida!.dataReferencia)}
            opcoes={OPCOES_SIM_NAO}
            registro={register('jaEstavaNoSaldo')}
          />
        )}
      </form>
    </DialogoConfirmacao>
  );
}
