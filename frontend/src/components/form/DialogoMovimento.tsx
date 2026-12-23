import { useEffect, useState, type ReactNode } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import type { Conta } from '@/api/contas';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { DadoFixo } from '@/components/form/DadoFixo';
import { GrupoOpcoes } from '@/components/form/GrupoOpcoes';
import { AvisoReferencia } from '@/components/ui/AvisoReferencia';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Valor } from '@/components/ui/Valor';
import { useContas } from '@/hooks/useContas';
import { avisoDeSaldo } from '@/lib/avisoDeSaldo';
import { hojeIso } from '@/lib/datas';
import {
  ehNegativo,
  lerValorDigitado,
  negar,
  valorParaDigitar,
  type ValorApi,
} from '@/lib/dinheiro';
import {
  efeitoNoSaldo,
  esquemaMovimento,
  perguntaAnterior,
  rotuloDaData,
  type DataMinima,
  type FormMovimento,
} from '@/lib/movimentoNaConta';
import { perguntaMesmoDia, posicaoNaReferencia } from '@/lib/referenciaDaConta';

const OPCOES_SIM_NAO = [
  { valor: 'nao', rotulo: 'Não' },
  { valor: 'sim', rotulo: 'Sim' },
];

type ContaInicial = { id: string; nome: string; arquivada: boolean };

export type DadosMovimento = {
  /** Com o sinal do tipo (ADR 0022). */
  valor: ValorApi;
  data: string;
  contaId: string;
  incluidoNoSaldoInicial: boolean;
};

type Props = {
  titulo: string;
  textoConfirmar: string;
  /** O que confirmar faz, e dicas. */
  children: ReactNode;
  tipo: 'RECEITA' | 'DESPESA';
  /** Com sinal, como na API. */
  valor: ValorApi;
  /** O valor aparece, mas não muda aqui. */
  valorFixo?: boolean;
  data: string;
  dataMinima?: DataMinima;
  /** Vem escolhida, a não ser que esteja arquivada ou não sirva. Null: a pessoa escolhe. */
  conta: ContaInicial | null;
  /** Sem ela, todas as ativas servem. */
  contaServe?: (conta: Conta) => boolean;
  confirmando: boolean;
  erro?: string;
  aoConfirmar: (dados: DadosMovimento) => void;
  aoCancelar: () => void;
};

/**
 * Cria um lançamento numa conta a partir de algo que o app já sabe: um previsto ou uma fatura. Valor, data e conta vêm
 * preenchidos. A data pode ser de antes do saldo que a pessoa informou: aí a tela pergunta se o valor já estava nesse
 * saldo, porque só ela sabe (ADR 0022).
 */
export function DialogoMovimento({
  titulo,
  textoConfirmar,
  children,
  tipo,
  valor,
  valorFixo = false,
  data: dataInicial,
  dataMinima,
  conta,
  contaServe = () => true,
  confirmando,
  erro,
  aoConfirmar,
  aoCancelar,
}: Props) {
  const consulta = useContas();
  const contas = consulta.data?.filter(contaServe);
  const contaArquivada = conta?.arquivada ?? false;
  // Só dá para saber com a lista carregada: a conta inicial não traz o tipo
  const contaNaoServe = consulta.data?.some((c) => c.id === conta?.id && !contaServe(c)) ?? false;
  const semConta = contas?.length === 0;
  const referenciaDa = (id: string) => contas?.find((c) => c.id === id)?.dataReferencia;
  // A data de antes do "Não", para devolver se a pessoa voltar para "Sim" ou trocar a conta
  const [dataAntesDoNao, setDataAntesDoNao] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    control,
    getValues,
    setValue,
    formState: { errors, isSubmitted },
  } = useForm<FormMovimento>({
    // O esquema muda com a conta escolhida; o React Hook Form relê esta função a cada render
    resolver: (valores, contexto, opcoes) =>
      zodResolver(esquemaMovimento(referenciaDa(valores.contaId), dataMinima))(
        valores,
        contexto,
        opcoes,
      ),
    defaultValues: {
      // A pessoa vê o valor positivo; o sinal vem do tipo
      valor: valorParaDigitar(valor),
      data: dataInicial,
      // A API recusa lançar em conta arquivada: o campo vem vazio para a pessoa escolher outra
      contaId: conta && !contaArquivada ? conta.id : '',
      jaEstavaAntes: '',
      jaEstavaNoSaldo: 'nao',
    },
  });

  // A lista pode chegar depois de o diálogo abrir, com a conta inicial já escolhida
  const contaInicialId = conta?.id;
  useEffect(() => {
    if (contaNaoServe && getValues('contaId') === contaInicialId) setValue('contaId', '');
  }, [contaNaoServe, contaInicialId, getValues, setValue]);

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

  const [valorDigitado, data, contaId, jaEstavaAntes, jaEstavaNoSaldo] = useWatch({
    control,
    name: ['valor', 'data', 'contaId', 'jaEstavaAntes', 'jaEstavaNoSaldo'],
  });
  const contaEscolhida = contas?.find((c) => c.id === contaId);
  const posicao =
    data && contaEscolhida ? posicaoNaReferencia(data, contaEscolhida.dataReferencia) : 'depois';
  // Com "Não" a data vira hoje e pode deixar de ser anterior: a pergunta fica, com a resposta dada
  const mostrarPerguntaAnterior =
    !!contaEscolhida && (posicao === 'antes' || jaEstavaAntes === 'nao');
  // Referência hoje: o "Não" já respondeu que o valor não estava no saldo daquele dia
  const mostrarPerguntaMesmoDia = posicao === 'mesmoDia' && jaEstavaAntes !== 'nao';
  // Fatura com crédito não tira dinheiro da conta, mesmo sendo um pagamento
  const saida = valorFixo
    ? ehNegativo(valor)
      ? negar(valor)
      : null
    : lerValorDigitado(valorDigitado);
  // Some ao salvar: o saldo recarrega já com o valor antes de a tela fechar, e o aviso o contaria duas vezes
  const avisoSaldo =
    tipo === 'DESPESA' && contaEscolhida
      ? avisoDeSaldo(contaEscolhida, {
          valor: saida,
          data,
          jaEstavaNoSaldo: mostrarPerguntaMesmoDia && jaEstavaNoSaldo === 'sim',
        })
      : null;

  const enviar = handleSubmit((form) => {
    const digitado = lerValorDigitado(form.valor)!;
    aoConfirmar({
      // Fixo, vai o de agora: ele pode ter mudado com o diálogo aberto
      valor: valorFixo ? valor : tipo === 'DESPESA' ? negar(digitado) : digitado,
      data: form.data,
      contaId: form.contaId,
      incluidoNoSaldoInicial: mostrarPerguntaMesmoDia && form.jaEstavaNoSaldo === 'sim',
    });
  });

  const opcoesConta = [
    ...(!conta || contaArquivada || contaNaoServe
      ? [{ valor: '', rotulo: 'Escolha a conta' }]
      : []),
    ...(contas ?? []).map((c) => ({ valor: c.id, rotulo: c.nome })),
  ];
  // Antes de a lista chegar, a conta inicial já precisa estar nas opções para vir escolhida
  if (
    conta &&
    !contaArquivada &&
    !contaNaoServe &&
    !opcoesConta.some((o) => o.valor === conta.id)
  ) {
    opcoesConta.push({ valor: conta.id, rotulo: conta.nome });
  }

  return (
    <DialogoConfirmacao
      titulo={titulo}
      textoConfirmar={textoConfirmar}
      confirmando={confirmando}
      erro={erro}
      aoConfirmar={enviar}
      aoCancelar={aoCancelar}
    >
      <form noValidate className="flex flex-col gap-4 text-texto" onSubmit={enviar}>
        <div className="space-y-2 text-sm text-texto-suave">{children}</div>
        {valorFixo ? (
          <DadoFixo rotulo="Valor">
            <Valor valor={ehNegativo(valor) ? negar(valor) : valor} />
          </DadoFixo>
        ) : (
          <Campo
            rotulo="Valor"
            inputMode="decimal"
            erro={errors.valor?.message}
            {...register('valor')}
          />
        )}
        {semConta ? (
          <div className="space-y-1 text-sm">
            <p className={errors.contaId ? 'text-erro' : 'text-texto-suave'}>
              Você precisa de uma conta corrente, poupança ou dinheiro.
            </p>
            <LinkTexto to="/contas/nova">Criar conta comum</LinkTexto>
          </div>
        ) : (
          <CampoSelecao
            rotulo="Conta"
            opcoes={opcoesConta}
            dica={
              contaArquivada
                ? `A conta ${conta?.nome} está arquivada. Escolha outra.`
                : contaNaoServe
                  ? `A conta ${conta?.nome} não recebe receita nem despesa. Escolha outra.`
                  : consulta.isError
                    ? 'Não foi possível carregar as outras contas.'
                    : undefined
            }
            erro={errors.contaId?.message}
            {...register('contaId', { onChange: aoTrocarConta })}
          />
        )}

        {mostrarPerguntaAnterior && (
          <GrupoOpcoes
            legenda={perguntaAnterior(tipo, contaEscolhida)}
            opcoes={OPCOES_SIM_NAO}
            erro={errors.jaEstavaAntes?.message}
            registro={register('jaEstavaAntes', {
              onChange: (e: { target: { value: string } }) => aoResponderAnterior(e.target.value),
            })}
          />
        )}
        <Campo
          rotulo={rotuloDaData(tipo, jaEstavaAntes)}
          type="date"
          min={dataMinima?.data}
          max={hojeIso()}
          erro={errors.data?.message}
          {...register('data')}
        />
        {mostrarPerguntaAnterior && jaEstavaAntes !== '' && (
          <AvisoReferencia>
            {efeitoNoSaldo(jaEstavaAntes, valorFixo ? valorParaDigitar(valor) : valorDigitado)}
          </AvisoReferencia>
        )}
        {mostrarPerguntaMesmoDia && (
          <GrupoOpcoes
            legenda={perguntaMesmoDia(contaEscolhida!.dataReferencia)}
            opcoes={OPCOES_SIM_NAO}
            registro={register('jaEstavaNoSaldo')}
          />
        )}
        {avisoSaldo && !confirmando && <AvisoReferencia>{avisoSaldo}</AvisoReferencia>}
      </form>
    </DialogoConfirmacao>
  );
}
