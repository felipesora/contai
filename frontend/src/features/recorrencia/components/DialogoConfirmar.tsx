import { useState } from 'react';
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
import {
  dataSugeridaParaConfirmar,
  efeitoNoSaldo,
  perguntaAnterior,
  rotuloDaData,
  textoConfirmar,
} from '@/features/recorrencia/lib/previstos';
import { useContas } from '@/hooks/useContas';
import { hojeIso } from '@/lib/datas';
import { lerValorDigitado, negar, valorParaDigitar } from '@/lib/dinheiro';
import { mensagemErro } from '@/lib/errosApi';
import { perguntaMesmoDia, posicaoNaReferencia } from '@/lib/referenciaDaConta';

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
 * Cria a receita ou despesa do previsto. Valor, data e conta vêm preenchidos e podem ser corrigidos.
 * A data sugerida pode ser de antes do saldo que a pessoa informou: aí a tela pergunta se o valor já
 * estava nesse saldo, porque só ela sabe (ADR 0022).
 */
export function DialogoConfirmar({ previsto, aoConcluir, aoCancelar }: Props) {
  const confirmar = useConfirmarPrevisto(previsto);
  const contas = useContas();
  // Null no cartão, que ainda não se confirma por esta tela
  const contaPrevista = previsto.conta;
  const contaArquivada = contaPrevista?.arquivada ?? false;
  const referenciaDa = (id: string) => contas.data?.find((c) => c.id === id)?.dataReferencia;
  // A data de antes do "Não", para devolver se a pessoa voltar para "Sim" ou trocar a conta
  const [dataAntesDoNao, setDataAntesDoNao] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    control,
    getValues,
    setValue,
    formState: { errors, isSubmitted },
  } = useForm<FormConfirmar>({
    // O esquema muda com a conta escolhida; o React Hook Form relê esta função a cada render
    resolver: (valores, contexto, opcoes) =>
      zodResolver(esquemaConfirmar(referenciaDa(valores.contaId)))(valores, contexto, opcoes),
    defaultValues: {
      // A pessoa vê o valor positivo; o sinal vem do tipo
      valor: valorParaDigitar(previsto.valor),
      data: dataSugeridaParaConfirmar(previsto),
      // A API recusa lançar em conta arquivada: o campo vem vazio para a pessoa escolher outra
      contaId: contaPrevista && !contaArquivada ? contaPrevista.id : '',
      jaEstavaAntes: '',
      jaEstavaNoSaldo: 'nao',
    },
  });

  const trocarData = (data: string) => setValue('data', data, { shouldValidate: isSubmitted });

  /** "Não": o dinheiro mudou depois do saldo informado, então a data passa a ser quando isso aconteceu. */
  const aoResponderAnterior = (resposta: string) => {
    if (resposta === 'nao') {
      setDataAntesDoNao(getValues('data'));
      trocarData(hojeIso());
    } else if (dataAntesDoNao !== null) {
      trocarData(dataAntesDoNao);
      setDataAntesDoNao(null);
    }
  };

  /** Outra conta, outra data de referência: a resposta deixa de valer e a pergunta recomeça. */
  const aoTrocarConta = () => {
    if (dataAntesDoNao !== null) {
      trocarData(dataAntesDoNao);
      setDataAntesDoNao(null);
    }
    setValue('jaEstavaAntes', '');
  };

  const [valorDigitado, data, contaId, jaEstavaAntes] = useWatch({
    control,
    name: ['valor', 'data', 'contaId', 'jaEstavaAntes'],
  });
  const contaEscolhida = contas.data?.find((c) => c.id === contaId);
  const posicao =
    data && contaEscolhida ? posicaoNaReferencia(data, contaEscolhida.dataReferencia) : 'depois';
  // Com "Não" a data vira hoje e pode deixar de ser anterior: a pergunta fica, com a resposta dada
  const mostrarPerguntaAnterior =
    !!contaEscolhida && (posicao === 'antes' || jaEstavaAntes === 'nao');
  // Referência hoje: o "Não" já respondeu que o valor não estava no saldo daquele dia
  const mostrarPerguntaMesmoDia = posicao === 'mesmoDia' && jaEstavaAntes !== 'nao';

  const enviar = handleSubmit((form) => {
    const valor = lerValorDigitado(form.valor)!;
    confirmar.mutate(
      {
        valor: previsto.tipo === 'DESPESA' ? negar(valor) : valor,
        data: form.data,
        contaId: form.contaId,
        incluidoNoSaldoInicial: mostrarPerguntaMesmoDia && form.jaEstavaNoSaldo === 'sim',
      },
      { onSuccess: () => aoConcluir(form.data) },
    );
  });

  const opcoesConta = [
    ...(contaArquivada ? [{ valor: '', rotulo: 'Escolha a conta' }] : []),
    ...(contas.data ?? []).map((c) => ({ valor: c.id, rotulo: c.nome })),
  ];
  // Antes de a lista chegar, a conta do previsto já precisa estar nas opções para vir escolhida
  if (
    contaPrevista &&
    !contaArquivada &&
    !opcoesConta.some((o) => o.valor === contaPrevista.id)
  ) {
    opcoesConta.push({ valor: contaPrevista.id, rotulo: contaPrevista.nome });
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
          Confirmar cria {previsto.tipo === 'RECEITA' ? 'uma receita' : 'uma despesa'} na conta
          escolhida.
        </p>
        <Campo
          rotulo="Valor"
          inputMode="decimal"
          erro={errors.valor?.message}
          {...register('valor')}
        />
        <CampoSelecao
          rotulo="Conta"
          opcoes={opcoesConta}
          dica={
            contaArquivada
              ? `A conta ${contaPrevista?.nome} está arquivada. Escolha outra.`
              : contas.isError
                ? 'Não foi possível carregar as outras contas.'
                : undefined
          }
          erro={errors.contaId?.message}
          {...register('contaId', { onChange: aoTrocarConta })}
        />

        {mostrarPerguntaAnterior && (
          <GrupoOpcoes
            legenda={perguntaAnterior(previsto.tipo, contaEscolhida)}
            opcoes={OPCOES_SIM_NAO}
            erro={errors.jaEstavaAntes?.message}
            registro={register('jaEstavaAntes', {
              onChange: (e: { target: { value: string } }) => aoResponderAnterior(e.target.value),
            })}
          />
        )}
        <Campo
          rotulo={rotuloDaData(previsto.tipo, jaEstavaAntes)}
          type="date"
          max={hojeIso()}
          erro={errors.data?.message}
          {...register('data')}
        />
        {mostrarPerguntaAnterior && jaEstavaAntes !== '' && (
          <AvisoReferencia>{efeitoNoSaldo(jaEstavaAntes, valorDigitado)}</AvisoReferencia>
        )}
        {mostrarPerguntaMesmoDia && (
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
