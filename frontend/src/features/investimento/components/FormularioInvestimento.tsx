import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import type { Conta } from '@/api/contas';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { GrupoOpcoes } from '@/components/form/GrupoOpcoes';
import { Alerta } from '@/components/ui/Alerta';
import { AvisoReferencia } from '@/components/ui/AvisoReferencia';
import type { DadosNovoInvestimento } from '@/features/investimento/api/investimentos';
import { CampoTipo } from '@/features/investimento/components/CampoTipo';
import { SemContaDeOrigem } from '@/features/investimento/components/SemContaDeOrigem';
import {
  esquemaNovoInvestimento,
  paraCriar,
  type FormNovoInvestimento,
} from '@/features/investimento/lib/esquemasInvestimento';
import { avisoDeSaldo } from '@/lib/avisoDeSaldo';
import { hojeIso } from '@/lib/datas';
import { lerValorDigitado } from '@/lib/dinheiro';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';
import { opcoesDeConta } from '@/lib/opcoesDeConta';
import {
  AVISO_LANCAMENTO_ANTERIOR,
  perguntaDaTransferencia,
  posicaoNaReferencia,
} from '@/lib/referenciaDaConta';

const CAMPOS_DO_BACKEND = [
  'nome',
  'tipo',
  'instituicao',
  'jaAplicado.aplicado',
  'jaAplicado.valorHoje',
  'aplicacao.contaId',
  'aplicacao.valor',
  'aplicacao.data',
] as const;

const OPCOES_JA_APLICADO = [
  { valor: 'sim', rotulo: 'Sim, já está aplicado' },
  { valor: 'nao', rotulo: 'Não, vou aplicar agora' },
];

const OPCOES_SIM_NAO = [
  { valor: 'nao', rotulo: 'Não' },
  { valor: 'sim', rotulo: 'Sim' },
];

type Props = {
  /** As contas ativas. */
  contas: Conta[];
  enviando: boolean;
  erro: Error | null;
  /** A cada mudança no formulário, para a recusa anterior sair da tela. */
  aoMudar: () => void;
  aoEnviar: (dados: DadosNovoInvestimento, aoErro: (erro: Error) => void) => void;
};

export function FormularioInvestimento({ contas, enviando, erro, aoMudar, aoEnviar }: Props) {
  const {
    register,
    handleSubmit,
    setError,
    setValue,
    control,
    formState: { errors },
  } = useForm<FormNovoInvestimento>({
    resolver: zodResolver(esquemaNovoInvestimento),
    defaultValues: {
      nome: '',
      tipo: '',
      instituicao: '',
      jaEstaAplicado: 'sim',
      jaAplicado: { aplicado: '', valorHoje: '' },
      aplicacao: {
        contaId: contas.length === 1 ? contas[0].id : '',
        valor: '',
        data: hojeIso(),
        jaSaiuDaConta: 'nao',
      },
    },
  });

  const [jaEstaAplicado, contaId, valor, data, jaSaiuDaConta] = useWatch({
    control,
    name: [
      'jaEstaAplicado',
      'aplicacao.contaId',
      'aplicacao.valor',
      'aplicacao.data',
      'aplicacao.jaSaiuDaConta',
    ],
  });
  const aplicarAgora = jaEstaAplicado === 'nao';
  const conta = contas.find((c) => c.id === contaId);
  const posicao = conta && data ? posicaoNaReferencia(data, conta.dataReferencia) : null;
  // Some ao salvar: o saldo recarrega já com o valor antes de a tela fechar, e o aviso o contaria duas vezes
  const avisoSaldo =
    conta && !enviando
      ? avisoDeSaldo(conta, {
          valor: lerValorDigitado(valor),
          data,
          jaEstavaNoSaldo: jaSaiuDaConta === 'sim',
        })
      : null;

  // A resposta vale para uma conta e uma data
  const refazerPergunta = () => setValue('aplicacao.jaSaiuDaConta', 'nao');

  const enviar = handleSubmit((form) =>
    aoEnviar(paraCriar(form, posicao === 'mesmoDia'), (erroApi) =>
      aplicarErrosDoBackend(erroApi, setError, CAMPOS_DO_BACKEND),
    ),
  );
  const mostrarErroGeral = erro !== null && errosDeCampo(erro, CAMPOS_DO_BACKEND).length === 0;

  return (
    <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar} onChange={aoMudar}>
      {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(erro)}</Alerta>}

      <Campo
        rotulo="Nome do produto"
        placeholder="Ex.: CDB 2028"
        erro={errors.nome?.message}
        {...register('nome')}
      />
      <CampoTipo erro={errors.tipo?.message} {...register('tipo')} />
      <Campo
        rotulo="Instituição (opcional)"
        placeholder="Ex.: Nubank, Itaú"
        erro={errors.instituicao?.message}
        {...register('instituicao')}
      />
      <GrupoOpcoes
        legenda="Esse dinheiro já está aplicado?"
        opcoes={OPCOES_JA_APLICADO}
        registro={register('jaEstaAplicado')}
      />

      {!aplicarAgora && (
        <>
          <Campo
            rotulo="Quanto você aplicou até agora?"
            inputMode="decimal"
            placeholder="0,00"
            dica="Só o que saiu do seu bolso. Não mexe no saldo de nenhuma conta."
            erro={errors.jaAplicado?.aplicado?.message}
            {...register('jaAplicado.aplicado')}
          />
          <Campo
            rotulo="Quanto vale hoje? (opcional)"
            inputMode="decimal"
            placeholder="0,00"
            dica="O valor que o app do banco mostra agora, já sem imposto."
            erro={errors.jaAplicado?.valorHoje?.message}
            {...register('jaAplicado.valorHoje')}
          />
        </>
      )}

      {aplicarAgora && contas.length === 0 && <SemContaDeOrigem />}
      {aplicarAgora && contas.length > 0 && (
        <>
          <CampoSelecao
            rotulo="De qual conta sai o dinheiro?"
            opcoes={opcoesDeConta(contas, null)}
            erro={errors.aplicacao?.contaId?.message}
            {...register('aplicacao.contaId', { onChange: refazerPergunta })}
          />
          <Campo
            rotulo="Quanto vai aplicar?"
            inputMode="decimal"
            placeholder="0,00"
            erro={errors.aplicacao?.valor?.message}
            {...register('aplicacao.valor')}
          />
          <Campo
            rotulo="Data da aplicação"
            type="date"
            max={hojeIso()}
            erro={errors.aplicacao?.data?.message}
            {...register('aplicacao.data', { onChange: refazerPergunta })}
          />
          {posicao === 'antes' && <AvisoReferencia>{AVISO_LANCAMENTO_ANTERIOR}</AvisoReferencia>}
          {conta && posicao === 'mesmoDia' && (
            <GrupoOpcoes
              legenda={perguntaDaTransferencia(conta, 'origem')}
              opcoes={OPCOES_SIM_NAO}
              registro={register('aplicacao.jaSaiuDaConta')}
            />
          )}
          {avisoSaldo && <AvisoReferencia>{avisoSaldo}</AvisoReferencia>}
        </>
      )}

      <BotaoEnviar
        enviando={enviando}
        textoEnviando="Criando…"
        disabled={aplicarAgora && contas.length === 0}
      >
        Criar produto
      </BotaoEnviar>
    </form>
  );
}
