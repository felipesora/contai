import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import type { Conta } from '@/api/contas';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { CamposRegra } from '@/components/form/CamposRegra';
import { DadoFixo } from '@/components/form/DadoFixo';
import { GrupoOpcoes } from '@/components/form/GrupoOpcoes';
import { Alerta } from '@/components/ui/Alerta';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { AvisoPrimeiraData } from '@/features/recorrencia/components/AvisoPrimeiraData';
import type { DadosNovaRecorrencia, Recorrencia } from '@/features/recorrencia/api/recorrencias';
import { nomeDoMes } from '@/features/recorrencia/lib/descricoes';
import { parametrosDaPrimeiraData } from '@/features/recorrencia/lib/primeiraData';
import {
  esquemaRecorrencia,
  paraDadosDaApi,
  type FormRecorrencia,
} from '@/features/recorrencia/lib/esquemasRecorrencia';
import { OPCOES_MES_DO_ANO, opcoesDeInicio } from '@/features/recorrencia/lib/opcoes';
import { useCartoes } from '@/hooks/useCartoes';
import { useCategorias } from '@/hooks/useCategorias';
import { ehContaComum } from '@/lib/contaComum';
import { valorParaDigitar } from '@/lib/dinheiro';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';
import { formatarMes, mesAtual } from '@/lib/mes';
import { opcoesDeCartao } from '@/lib/opcoesDeCartao';
import { opcoesDeCategoriaDoLancamento } from '@/lib/opcoesDeCategoria';
import { opcoesDeConta } from '@/lib/opcoesDeConta';
import { fraseDoAjuste } from '@/lib/regraDeData';

const CAMPOS_DO_BACKEND = ['nome', 'valor', 'contaId', 'cartaoId', 'categoriaId'] as const;

const ROTULOS_TIPO = { DESPESA: 'Despesa', RECEITA: 'Receita' } as const;

const OPCOES_TIPO = [
  { valor: 'DESPESA', rotulo: ROTULOS_TIPO.DESPESA },
  { valor: 'RECEITA', rotulo: ROTULOS_TIPO.RECEITA },
] as const;

const OPCOES_SAI_DE = [
  { valor: 'CONTA', rotulo: 'Uma conta' },
  { valor: 'CARTAO', rotulo: 'Um cartão' },
] as const;

const OPCOES_FREQUENCIA = [
  { valor: 'MENSAL', rotulo: 'Todo mês' },
  { valor: 'ANUAL', rotulo: 'Todo ano' },
] as const;

/** A cobrança no cartão cai no próprio dia, sem passar para dia de banco (ADR 0027). */
const FRASE_NO_CARTAO = 'Cai nesse dia, mesmo no fim de semana.';

type Props = {
  /** As contas ativas. As de investimento não são oferecidas. */
  contas: Conta[];
  /** Na edição, a recorrência como está: tipo, frequência, mês do ano e início ficam só para leitura. */
  recorrencia?: Recorrencia;
  enviando: boolean;
  erro: Error | null;
  textoBotao: string;
  aoEnviar: (dados: DadosNovaRecorrencia, aoErro: (erro: Error) => void) => void;
};

function valoresIniciais(
  contas: Conta[],
  contaAtual: Recorrencia['conta'],
  recorrencia?: Recorrencia,
): FormRecorrencia {
  // Com mais de uma conta, nenhuma vem escolhida: a recorrência na conta errada passaria despercebida
  const unicaConta = contas.length === 1 ? contas[0].id : '';
  if (recorrencia) {
    return {
      tipo: recorrencia.tipo,
      nome: recorrencia.nome,
      // A pessoa vê o valor positivo; o sinal vem do tipo
      valor: valorParaDigitar(recorrencia.valor),
      saiDe: recorrencia.cartao ? 'CARTAO' : 'CONTA',
      contaId: contaAtual?.id ?? unicaConta,
      cartaoId: recorrencia.cartao?.id ?? '',
      categoriaId: recorrencia.categoria?.id ?? '',
      frequencia: recorrencia.frequencia,
      mesDoAno: String(recorrencia.mesDoAno ?? 1),
      tipoRegra: recorrencia.regra.tipo,
      numeroRegra: recorrencia.regra.numero === null ? '' : String(recorrencia.regra.numero),
      inicio: recorrencia.inicio,
    };
  }
  const agora = mesAtual();
  return {
    tipo: 'DESPESA',
    nome: '',
    valor: '',
    saiDe: 'CONTA',
    contaId: unicaConta,
    cartaoId: '',
    categoriaId: '',
    frequencia: 'MENSAL',
    mesDoAno: String(Number(agora.slice(5))),
    tipoRegra: 'DIA_FIXO',
    numeroRegra: '',
    inicio: agora,
  };
}

/** Receita ou despesa que se repete: o mesmo formulário cria e edita. */
export function FormularioRecorrencia({
  contas: ativas,
  recorrencia,
  enviando,
  erro,
  textoBotao,
  aoEnviar,
}: Props) {
  const editando = recorrencia !== undefined;
  const contas = ativas.filter(ehContaComum);
  // Recorrência antiga em investimento: a conta sai das opções, e a pessoa escolhe outra
  const emInvestimento = ativas.some((c) => c.id === recorrencia?.conta?.id && !ehContaComum(c));
  const contaAtual = emInvestimento ? null : (recorrencia?.conta ?? null);
  const semConta = contas.length === 0 && !contaAtual;
  const {
    register,
    handleSubmit,
    setError,
    setValue,
    getValues,
    control,
    formState: { errors },
  } = useForm<FormRecorrencia>({
    resolver: zodResolver(esquemaRecorrencia),
    defaultValues: valoresIniciais(contas, contaAtual, recorrencia),
  });

  const [tipo, saiDe, frequencia, tipoRegra, mesDoAno, numeroRegra, inicio] = useWatch({
    control,
    name: ['tipo', 'saiDe', 'frequencia', 'tipoRegra', 'mesDoAno', 'numeroRegra', 'inicio'],
  });
  const noCartao = saiDe === 'CARTAO';
  const cartoes = useCartoes();
  const cartaoAtual = recorrencia?.cartao ?? null;
  const semCartao = cartoes.isSuccess && cartoes.data.length === 0 && !cartaoAtual;

  /** Com um cartão só, ele já vem escolhido, como a conta. */
  const aoTrocarSaiDe = (novo: FormRecorrencia['saiDe']) => {
    const unico = cartoes.data?.length === 1 ? cartoes.data[0].id : '';
    if (novo === 'CARTAO' && !getValues('cartaoId')) setValue('cartaoId', unico);
  };

  const categorias = useCategorias();
  const opcoesCategoria = opcoesDeCategoriaDoLancamento(
    tipo,
    categorias.data,
    recorrencia?.categoria ?? null,
  );

  const enviar = handleSubmit((form) =>
    aoEnviar(paraDadosDaApi(form), (erroApi) =>
      aplicarErrosDoBackend(erroApi, setError, CAMPOS_DO_BACKEND),
    ),
  );

  const mostrarErroGeral = erro !== null && errosDeCampo(erro, CAMPOS_DO_BACKEND).length === 0;

  return (
    <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
      {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(erro)}</Alerta>}

      {editando ? (
        <DadoFixo rotulo="Tipo">{ROTULOS_TIPO[recorrencia.tipo]}</DadoFixo>
      ) : (
        <GrupoOpcoes
          legenda="Tipo"
          opcoes={[...OPCOES_TIPO]}
          registro={register('tipo', {
            onChange: (e) => {
              // Categoria é de um tipo só: ao trocar o tipo, a escolhida deixa de valer
              setValue('categoriaId', '');
              // Receita só entra em conta
              if (e.target.value === 'RECEITA') setValue('saiDe', 'CONTA');
            },
          })}
        />
      )}

      <Campo
        rotulo="Nome"
        placeholder="Ex.: Salário, Aluguel"
        erro={errors.nome?.message}
        {...register('nome')}
      />
      <Campo
        rotulo="Valor"
        inputMode="decimal"
        placeholder="0,00"
        erro={errors.valor?.message}
        {...register('valor')}
      />
      {tipo === 'DESPESA' && (
        <GrupoOpcoes
          legenda="Sai de"
          opcoes={[...OPCOES_SAI_DE]}
          registro={register('saiDe', { onChange: (e) => aoTrocarSaiDe(e.target.value) })}
        />
      )}
      {!noCartao && !semConta && (
        <CampoSelecao
          rotulo="Conta"
          opcoes={opcoesDeConta(contas, contaAtual)}
          dica={
            emInvestimento
              ? `A conta ${recorrencia?.conta?.nome} é de investimento e não recebe receita nem despesa.`
              : undefined
          }
          erro={errors.contaId?.message}
          {...register('contaId')}
        />
      )}
      {!noCartao && semConta && (
        <div className="space-y-1 text-sm">
          <p className={errors.contaId ? 'text-erro' : 'text-texto-suave'}>
            Você precisa de uma conta corrente, poupança ou dinheiro.
          </p>
          <LinkTexto to="/contas/nova">Criar conta comum</LinkTexto>
        </div>
      )}
      {noCartao && !semCartao && (
        <CampoSelecao
          rotulo="Cartão"
          opcoes={opcoesDeCartao(cartoes.data, cartaoAtual)}
          dica={
            cartoes.isError
              ? 'Não foi possível carregar os cartões.'
              : 'Vira uma compra na fatura. O saldo só muda quando você pagar.'
          }
          erro={errors.cartaoId?.message}
          {...register('cartaoId')}
        />
      )}
      {noCartao && semCartao && (
        <div className="space-y-1 text-sm">
          <p className={errors.cartaoId ? 'text-erro' : 'text-texto-suave'}>
            Você ainda não tem cartões.
          </p>
          <LinkTexto to="/cartoes/novo">Cadastrar o primeiro cartão</LinkTexto>
        </div>
      )}
      <CampoSelecao
        rotulo="Categoria"
        opcoes={opcoesCategoria}
        dica={
          categorias.isError
            ? 'Não foi possível carregar as categorias. Dá para salvar assim mesmo.'
            : undefined
        }
        erro={errors.categoriaId?.message}
        {...register('categoriaId')}
      />

      {editando ? (
        <DadoFixo rotulo="Frequência">
          {recorrencia.frequencia === 'ANUAL' && recorrencia.mesDoAno
            ? `Todo ano, em ${nomeDoMes(recorrencia.mesDoAno)}`
            : 'Todo mês'}
        </DadoFixo>
      ) : (
        <>
          <GrupoOpcoes
            legenda="Frequência"
            opcoes={[...OPCOES_FREQUENCIA]}
            registro={register('frequencia')}
          />
          {frequencia === 'ANUAL' && (
            <CampoSelecao
              rotulo="Mês do ano"
              opcoes={OPCOES_MES_DO_ANO}
              erro={errors.mesDoAno?.message}
              {...register('mesDoAno')}
            />
          )}
        </>
      )}

      <CamposRegra
        legenda="Quando cai"
        tipo={tipoRegra}
        registroTipo={register('tipoRegra')}
        registroNumero={register('numeroRegra')}
        erro={errors.numeroRegra?.message}
        numero={numeroRegra}
        explicacao={
          noCartao && tipoRegra !== 'DIA_UTIL' ? FRASE_NO_CARTAO : fraseDoAjuste(tipo, tipoRegra)
        }
      />

      {editando ? (
        <DadoFixo
          rotulo="Início"
          dica="Tipo, frequência e início não mudam. Para trocar, encerre esta recorrência e crie outra."
        >
          {formatarMes(recorrencia.inicio)}
        </DadoFixo>
      ) : (
        <>
          <CampoSelecao
            rotulo="Início"
            opcoes={opcoesDeInicio(mesAtual())}
            erro={errors.inicio?.message}
            {...register('inicio')}
          />
          <AvisoPrimeiraData
            parametros={parametrosDaPrimeiraData({
              tipo,
              saiDe,
              frequencia,
              mesDoAno,
              tipoRegra,
              numeroRegra,
              inicio,
            })}
            aoComecarEm={(mes) => setValue('inicio', mes, { shouldDirty: true })}
          />
        </>
      )}

      <BotaoEnviar enviando={enviando} textoEnviando="Salvando…">
        {textoBotao}
      </BotaoEnviar>
    </form>
  );
}
