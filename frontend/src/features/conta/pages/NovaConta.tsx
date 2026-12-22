import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { Alerta } from '@/components/ui/Alerta';
import { TIPOS_CONTA, type TipoConta } from '@/api/contas';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { useCriarConta } from '@/features/conta/hooks/useContasEscrita';
import { esquemaNovaConta, type FormNovaConta } from '@/features/conta/lib/esquemasConta';
import { ROTULOS_TIPO_CONTA } from '@/features/conta/lib/regrasConta';
import { useAviso } from '@/hooks/useAviso';
import { lerValorDigitado } from '@/lib/dinheiro';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';
import { destinoDeVolta } from '@/lib/voltarPara';
import { oQueLancarDoEstado } from '@/features/conta/lib/regrasConta';
import { COLUNA_CENTRAL } from '@/lib/estilos';

const CAMPOS_DO_BACKEND = ['nome', 'tipo', 'instituicao', 'produto', 'saldoDeHoje'] as const;

const OPCOES_TIPO = TIPOS_CONTA.map((tipo) => ({ valor: tipo, rotulo: ROTULOS_TIPO_CONTA[tipo] }));

const opcional = (texto: string) => (texto.trim() ? texto.trim() : null);

/** `?tipo=INVESTIMENTO` vem do "Criar conta de investimento" do Novo lançamento; outro valor qualquer é ignorado. */
function tipoDaUrl(valor: string | null): TipoConta {
  return TIPOS_CONTA.find((tipo) => tipo === valor) ?? 'CORRENTE';
}

export function NovaConta() {
  const navigate = useNavigate();
  const avisar = useAviso();
  const [parametros] = useSearchParams();
  const estado = useLocation().state;
  // Quem veio do Novo lançamento volta para ele, com a conta nova já entre as opções
  const voltarPara = destinoDeVolta(estado, '');
  const criar = useCriarConta();
  const {
    register,
    handleSubmit,
    setError,
    control,
    formState: { errors },
  } = useForm<FormNovaConta>({
    resolver: zodResolver(esquemaNovaConta),
    defaultValues: {
      nome: '',
      tipo: tipoDaUrl(parametros.get('tipo')),
      instituicao: '',
      produto: '',
      saldoDeHoje: '',
    },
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
        onSuccess: (conta) => {
          avisar(`Conta ${conta.nome} criada.`);
          if (voltarPara) {
            navigate(voltarPara, { state: { oQueLancar: oQueLancarDoEstado(estado) } });
          } else {
            navigate(`/contas/${conta.id}`);
          }
        },
        onError: (erro) => aplicarErrosDoBackend(erro, setError, CAMPOS_DO_BACKEND),
      },
    ),
  );

  const mostrarErroGeral =
    criar.isError && errosDeCampo(criar.error, CAMPOS_DO_BACKEND).length === 0;

  return (
    <section className={COLUNA_CENTRAL}>
      <CabecalhoTela titulo="Nova conta" voltarPara={voltarPara || '/contas'} />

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
          dica="Abra o app do seu banco e copie o saldo que aparece agora. Você não precisa lançar o que já aconteceu antes de hoje. Se não tem nada, deixe em branco."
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
