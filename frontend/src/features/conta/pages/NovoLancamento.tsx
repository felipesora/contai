import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate, useParams } from 'react-router-dom';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { Alerta } from '@/components/ui/Alerta';
import type { Conta } from '@/features/conta/api/contas';
import { AvisoReferencia } from '@/features/conta/components/AvisoReferencia';
import { CabecalhoTela } from '@/features/conta/components/CabecalhoTela';
import { ComConta } from '@/features/conta/components/ComConta';
import { GrupoOpcoes } from '@/features/conta/components/GrupoOpcoes';
import { useCriarLancamento } from '@/features/conta/hooks/useContas';
import { esquemaNovoLancamento, type FormNovoLancamento } from '@/features/conta/lib/esquemasConta';
import {
  AVISO_LANCAMENTO_ANTERIOR,
  PERGUNTA_MESMO_DIA,
  posicaoNaReferencia,
} from '@/features/conta/lib/regrasConta';
import { useMes } from '@/hooks/useMes';
import { hojeIso, mesDaData } from '@/lib/datas';
import { lerValorDigitado, negar } from '@/lib/dinheiro';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';

const CAMPOS_DO_BACKEND = ['valor', 'data', 'descricao'] as const;

const OPCOES_TIPO = [
  { valor: 'DESPESA', rotulo: 'Despesa' },
  { valor: 'RECEITA', rotulo: 'Receita' },
];

const OPCOES_SIM_NAO = [
  { valor: 'nao', rotulo: 'Não' },
  { valor: 'sim', rotulo: 'Sim' },
];

export function NovoLancamento() {
  const { contaId = '' } = useParams();
  return (
    <section className="max-w-lg space-y-6">
      <ComConta contaId={contaId}>{(conta) => <Formulario conta={conta} />}</ComConta>
    </section>
  );
}

function Formulario({ conta }: { conta: Conta }) {
  const navigate = useNavigate();
  const { setMes } = useMes();
  const criar = useCriarLancamento();
  const {
    register,
    handleSubmit,
    setError,
    control,
    formState: { errors },
  } = useForm<FormNovoLancamento>({
    resolver: zodResolver(esquemaNovoLancamento),
    defaultValues: {
      tipo: 'DESPESA',
      valor: '',
      data: hojeIso(),
      descricao: '',
      jaEstavaNoSaldo: 'nao',
    },
  });

  const data = useWatch({ control, name: 'data' });
  const posicao = data ? posicaoNaReferencia(data, conta.dataReferencia) : 'depois';

  const enviar = handleSubmit((form) => {
    const valor = lerValorDigitado(form.valor)!;
    criar.mutate(
      {
        contaId: conta.id,
        tipo: form.tipo,
        // Valor com sinal (ADR 0022): a pessoa digita positivo, a despesa sai negativa.
        valor: form.tipo === 'DESPESA' ? negar(valor) : valor,
        data: form.data,
        descricao: form.descricao.trim() || null,
        incluidoNoSaldoInicial:
          posicaoNaReferencia(form.data, conta.dataReferencia) === 'mesmoDia' &&
          form.jaEstavaNoSaldo === 'sim',
      },
      {
        onSuccess: () => {
          // Volta para o extrato já no mês do lançamento, para ele aparecer na lista.
          setMes(mesDaData(form.data));
          navigate(`/contas/${conta.id}`);
        },
        onError: (erro) => aplicarErrosDoBackend(erro, setError, CAMPOS_DO_BACKEND),
      },
    );
  });

  const mostrarErroGeral =
    criar.isError && errosDeCampo(criar.error, CAMPOS_DO_BACKEND).length === 0;

  return (
    <>
      <CabecalhoTela
        titulo="Novo lançamento"
        subtitulo={conta.nome}
        voltarPara={`/contas/${conta.id}`}
      />

      <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
        {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(criar.error)}</Alerta>}

        <GrupoOpcoes legenda="Tipo" opcoes={OPCOES_TIPO} registro={register('tipo')} />
        <Campo
          rotulo="Valor"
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

        {posicao === 'antes' && <AvisoReferencia>{AVISO_LANCAMENTO_ANTERIOR}</AvisoReferencia>}
        {posicao === 'mesmoDia' && (
          <GrupoOpcoes
            legenda={PERGUNTA_MESMO_DIA}
            opcoes={OPCOES_SIM_NAO}
            registro={register('jaEstavaNoSaldo')}
          />
        )}

        <Campo
          rotulo="Descrição (opcional)"
          placeholder="Ex.: Mercado"
          erro={errors.descricao?.message}
          {...register('descricao')}
        />

        <BotaoEnviar enviando={criar.isPending} textoEnviando="Salvando…">
          Salvar lançamento
        </BotaoEnviar>
      </form>
    </>
  );
}
