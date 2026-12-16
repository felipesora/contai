import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate, useParams } from 'react-router-dom';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { Alerta } from '@/components/ui/Alerta';
import type { Conta } from '@/features/conta/api/contas';
import { CabecalhoTela } from '@/features/conta/components/CabecalhoTela';
import { ComConta } from '@/features/conta/components/ComConta';
import { Valor } from '@/features/conta/components/Valor';
import { useCorrigirSaldo } from '@/features/conta/hooks/useContas';
import { esquemaCorrigirSaldo, type FormCorrigirSaldo } from '@/features/conta/lib/esquemasConta';
import { lerValorDigitado } from '@/lib/dinheiro';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';

const CAMPOS_DO_BACKEND = ['saldoDeHoje'] as const;

export function CorrigirSaldo() {
  const { contaId = '' } = useParams();
  return (
    <section className="max-w-lg space-y-6">
      <ComConta contaId={contaId}>{(conta) => <Formulario conta={conta} />}</ComConta>
    </section>
  );
}

function Formulario({ conta }: { conta: Conta }) {
  const navigate = useNavigate();
  const corrigir = useCorrigirSaldo(conta.id);
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<FormCorrigirSaldo>({
    resolver: zodResolver(esquemaCorrigirSaldo),
    defaultValues: { saldoDeHoje: '' },
  });

  const enviar = handleSubmit(({ saldoDeHoje }) =>
    corrigir.mutate(lerValorDigitado(saldoDeHoje, { permitirNegativo: true })!, {
      onSuccess: () => navigate(`/contas/${conta.id}`),
      onError: (erro) => aplicarErrosDoBackend(erro, setError, CAMPOS_DO_BACKEND),
    }),
  );

  const mostrarErroGeral =
    corrigir.isError && errosDeCampo(corrigir.error, CAMPOS_DO_BACKEND).length === 0;

  return (
    <>
      <CabecalhoTela
        titulo="Corrigir saldo de hoje"
        subtitulo={conta.nome}
        voltarPara={`/contas/${conta.id}`}
      />
      <p className="text-texto-suave">
        O saldo atual no app é <Valor valor={conta.saldoAtual} className="font-semibold" />. Se o
        banco mostra outro valor, informe o de agora: ele passa a ser o saldo de referência, e os
        lançamentos que você já fez continuam no histórico.
      </p>

      <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
        {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(corrigir.error)}</Alerta>}
        <Campo
          rotulo="Quanto tem nessa conta hoje?"
          inputMode="decimal"
          placeholder="0,00"
          erro={errors.saldoDeHoje?.message}
          {...register('saldoDeHoje')}
        />
        <BotaoEnviar enviando={corrigir.isPending} textoEnviando="Salvando…">
          Salvar saldo de hoje
        </BotaoEnviar>
      </form>
    </>
  );
}
