import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate } from 'react-router-dom';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { Alerta } from '@/components/ui/Alerta';
import { TIPOS_CONTA } from '@/features/conta/api/contas';
import { CabecalhoTela } from '@/features/conta/components/CabecalhoTela';
import { useCriarConta } from '@/features/conta/hooks/useContas';
import { esquemaNovaConta, type FormNovaConta } from '@/features/conta/lib/esquemasConta';
import { ROTULOS_TIPO_CONTA } from '@/features/conta/lib/regrasConta';
import { lerValorDigitado } from '@/lib/dinheiro';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';

const CAMPOS_DO_BACKEND = ['nome', 'tipo', 'instituicao', 'produto', 'saldoDeHoje'] as const;

const OPCOES_TIPO = TIPOS_CONTA.map((tipo) => ({ valor: tipo, rotulo: ROTULOS_TIPO_CONTA[tipo] }));

const opcional = (texto: string) => (texto.trim() ? texto.trim() : null);

export function NovaConta() {
  const navigate = useNavigate();
  const criar = useCriarConta();
  const {
    register,
    handleSubmit,
    setError,
    control,
    formState: { errors },
  } = useForm<FormNovaConta>({
    resolver: zodResolver(esquemaNovaConta),
    defaultValues: { nome: '', tipo: 'CORRENTE', instituicao: '', produto: '', saldoDeHoje: '' },
  });
  const ehInvestimento = useWatch({ control, name: 'tipo' }) === 'INVESTIMENTO';

  const enviar = handleSubmit((form) =>
    criar.mutate(
      {
        nome: form.nome.trim(),
        tipo: form.tipo,
        instituicao: opcional(form.instituicao),
        produto: form.tipo === 'INVESTIMENTO' ? opcional(form.produto) : null,
        // O esquema já validou o texto: aqui ele sempre vira um valor.
        saldoDeHoje: lerValorDigitado(form.saldoDeHoje, { permitirNegativo: true })!,
      },
      {
        onSuccess: (conta) => navigate(`/contas/${conta.id}`),
        onError: (erro) => aplicarErrosDoBackend(erro, setError, CAMPOS_DO_BACKEND),
      },
    ),
  );

  const mostrarErroGeral =
    criar.isError && errosDeCampo(criar.error, CAMPOS_DO_BACKEND).length === 0;

  return (
    <section className="max-w-lg space-y-6">
      <CabecalhoTela titulo="Nova conta" voltarPara="/contas" />

      <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
        {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(criar.error)}</Alerta>}

        <Campo
          rotulo="Nome da conta"
          placeholder="Ex.: Nubank"
          erro={errors.nome?.message}
          {...register('nome')}
        />
        <CampoSelecao
          rotulo="Tipo"
          opcoes={OPCOES_TIPO}
          erro={errors.tipo?.message}
          {...register('tipo')}
        />
        {ehInvestimento && (
          <Campo
            rotulo="Produto"
            placeholder="Ex.: CDB, Tesouro Selic, ações"
            erro={errors.produto?.message}
            {...register('produto')}
          />
        )}
        <Campo
          rotulo="Instituição (opcional)"
          placeholder="Ex.: Nubank, Itaú"
          erro={errors.instituicao?.message}
          {...register('instituicao')}
        />
        <Campo
          rotulo="Quanto tem nessa conta hoje?"
          inputMode="decimal"
          placeholder="0,00"
          dica="O valor que aparece no app do banco agora. Lançamentos de antes de hoje não mudam esse saldo."
          erro={errors.saldoDeHoje?.message}
          {...register('saldoDeHoje')}
        />

        <BotaoEnviar enviando={criar.isPending} textoEnviando="Criando…">
          Criar conta
        </BotaoEnviar>
      </form>
    </section>
  );
}
