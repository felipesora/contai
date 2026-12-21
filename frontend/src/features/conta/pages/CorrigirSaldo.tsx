import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate, useParams } from 'react-router-dom';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { Alerta } from '@/components/ui/Alerta';
import type { Conta } from '@/api/contas';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { ComConta } from '@/features/conta/components/ComConta';
import { Valor } from '@/components/ui/Valor';
import { useCorrigirSaldo, useExtrato } from '@/features/conta/hooks/useContasEscrita';
import { lancamentosDeHoje } from '@/features/conta/lib/regrasConta';
import { esquemaCorrigirSaldo, type FormCorrigirSaldo } from '@/features/conta/lib/esquemasConta';
import { hojeIso } from '@/lib/datas';
import { lerValorDigitado } from '@/lib/dinheiro';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';
import { mesAtual } from '@/lib/mes';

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
  // Só para o aviso: carregando ou com erro, o formulário funciona igual, sem ele
  const extrato = useExtrato(conta.id, mesAtual());
  const deHoje = extrato.data ? lancamentosDeHoje(extrato.data, hojeIso()) : null;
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
      <p className="text-sm text-texto-suave">
        Exemplo: se o banco mostra R$ 2.000,00 e você já lançou hoje uma receita de R$ 500,00,
        informe R$ 2.000,00. O saldo fica R$ 2.000,00, e não R$ 2.500,00, porque o banco já conta
        essa receita.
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
        {deHoje && deHoje.quantidade > 0 && (
          <p role="note" className="rounded-campo bg-alerta-fundo p-3 text-sm text-alerta">
            Os lançamentos de hoje que você já registrou ({deHoje.quantidade}{' '}
            {deHoje.quantidade === 1 ? 'lançamento' : 'lançamentos'}, total{' '}
            <Valor valor={deHoje.total} neutro />) vão ser considerados como já incluídos nesse
            valor.
          </p>
        )}
        <BotaoEnviar enviando={corrigir.isPending} textoEnviando="Salvando…">
          Salvar saldo de hoje
        </BotaoEnviar>
      </form>
    </>
  );
}
