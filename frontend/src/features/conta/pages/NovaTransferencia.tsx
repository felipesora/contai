import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate, useParams } from 'react-router-dom';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { Alerta } from '@/components/ui/Alerta';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import type { Conta } from '@/features/conta/api/contas';
import { AvisoReferencia } from '@/features/conta/components/AvisoReferencia';
import { CabecalhoTela } from '@/features/conta/components/CabecalhoTela';
import { ComConta } from '@/features/conta/components/ComConta';
import { useCriarTransferencia } from '@/features/conta/hooks/useContas';
import {
  esquemaNovaTransferencia,
  type FormNovaTransferencia,
} from '@/features/conta/lib/esquemasConta';
import { AVISO_LANCAMENTO_ANTERIOR, posicaoNaReferencia } from '@/features/conta/lib/regrasConta';
import { useMes } from '@/hooks/useMes';
import { hojeIso, mesDaData } from '@/lib/datas';
import { lerValorDigitado } from '@/lib/dinheiro';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';

const CAMPOS_DO_BACKEND = [
  'contaOrigemId',
  'contaDestinoId',
  'valor',
  'data',
  'descricao',
] as const;

export function NovaTransferencia() {
  const { contaId = '' } = useParams();
  return (
    <section className="max-w-lg space-y-6">
      <ComConta contaId={contaId}>
        {(conta, contas) => <Formulario conta={conta} contas={contas} />}
      </ComConta>
    </section>
  );
}

function Formulario({ conta, contas }: { conta: Conta; contas: Conta[] }) {
  const navigate = useNavigate();
  const { setMes } = useMes();
  const transferir = useCriarTransferencia();
  const outras = contas.filter((c) => c.id !== conta.id);
  const {
    register,
    handleSubmit,
    setError,
    control,
    formState: { errors },
  } = useForm<FormNovaTransferencia>({
    resolver: zodResolver(esquemaNovaTransferencia),
    defaultValues: {
      contaOrigemId: conta.id,
      contaDestinoId: outras[0]?.id ?? '',
      valor: '',
      data: hojeIso(),
      descricao: '',
    },
  });

  // Antes da data de referência de qualquer das duas contas, a transferência só entra no histórico dela.
  const [data, origemId, destinoId] = useWatch({
    control,
    name: ['data', 'contaOrigemId', 'contaDestinoId'],
  });
  const envolvidas = contas.filter((c) => c.id === origemId || c.id === destinoId);
  const antesDaReferencia =
    Boolean(data) &&
    envolvidas.some((c) => posicaoNaReferencia(data, c.dataReferencia) === 'antes');

  const enviar = handleSubmit((form) =>
    transferir.mutate(
      {
        contaOrigemId: form.contaOrigemId,
        contaDestinoId: form.contaDestinoId,
        valor: lerValorDigitado(form.valor)!,
        data: form.data,
        descricao: form.descricao.trim() || null,
      },
      {
        onSuccess: () => {
          setMes(mesDaData(form.data));
          navigate(`/contas/${conta.id}`);
        },
        onError: (erro) => aplicarErrosDoBackend(erro, setError, CAMPOS_DO_BACKEND),
      },
    ),
  );

  const mostrarErroGeral =
    transferir.isError && errosDeCampo(transferir.error, CAMPOS_DO_BACKEND).length === 0;

  const cabecalho = (
    <CabecalhoTela
      titulo="Transferir"
      subtitulo="Entre as suas contas. Aplicação e resgate de investimento também são transferências."
      voltarPara={`/contas/${conta.id}`}
    />
  );

  if (outras.length === 0) {
    return (
      <>
        {cabecalho}
        <Vazio>
          <p>Para transferir, você precisa de pelo menos duas contas.</p>
          <LinkTexto to="/contas/nova" className="mt-2 inline-block">
            Criar outra conta
          </LinkTexto>
        </Vazio>
      </>
    );
  }

  const opcoes = contas.map((c) => ({ valor: c.id, rotulo: c.nome }));

  return (
    <>
      {cabecalho}
      <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
        {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(transferir.error)}</Alerta>}

        <CampoSelecao
          rotulo="Sai de"
          opcoes={opcoes}
          erro={errors.contaOrigemId?.message}
          {...register('contaOrigemId')}
        />
        <CampoSelecao
          rotulo="Vai para"
          opcoes={opcoes}
          erro={errors.contaDestinoId?.message}
          {...register('contaDestinoId')}
        />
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
        {antesDaReferencia && <AvisoReferencia>{AVISO_LANCAMENTO_ANTERIOR}</AvisoReferencia>}
        <Campo
          rotulo="Descrição (opcional)"
          placeholder="Ex.: Aplicação na reserva"
          erro={errors.descricao?.message}
          {...register('descricao')}
        />

        <BotaoEnviar enviando={transferir.isPending} textoEnviando="Transferindo…">
          Transferir
        </BotaoEnviar>
      </form>
    </>
  );
}
