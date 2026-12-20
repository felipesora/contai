import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import type { Conta } from '@/api/contas';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { GrupoOpcoes } from '@/components/form/GrupoOpcoes';
import { Alerta } from '@/components/ui/Alerta';
import { AvisoPrimeiraData } from '@/features/recorrencia/components/AvisoPrimeiraData';
import type { DadosNovaRecorrencia, Recorrencia } from '@/features/recorrencia/api/recorrencias';
import { fraseDoAjuste, nomeDoMes } from '@/features/recorrencia/lib/descricoes';
import { parametrosDaPrimeiraData } from '@/features/recorrencia/lib/primeiraData';
import {
  esquemaRecorrencia,
  paraDadosDaApi,
  type FormRecorrencia,
} from '@/features/recorrencia/lib/esquemasRecorrencia';
import {
  OPCOES_MES_DO_ANO,
  opcoesDeConta,
  opcoesDeInicio,
} from '@/features/recorrencia/lib/opcoes';
import { useCategorias } from '@/hooks/useCategorias';
import { valorParaDigitar } from '@/lib/dinheiro';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';
import { formatarMes, mesAtual } from '@/lib/mes';
import { opcoesDeCategoriaDoLancamento } from '@/lib/opcoesDeCategoria';

const CAMPOS_DO_BACKEND = ['nome', 'valor', 'contaId', 'categoriaId'] as const;

const ROTULOS_TIPO = { DESPESA: 'Despesa', RECEITA: 'Receita' } as const;

const OPCOES_TIPO = [
  { valor: 'DESPESA', rotulo: ROTULOS_TIPO.DESPESA },
  { valor: 'RECEITA', rotulo: ROTULOS_TIPO.RECEITA },
] as const;

const OPCOES_FREQUENCIA = [
  { valor: 'MENSAL', rotulo: 'Todo mês' },
  { valor: 'ANUAL', rotulo: 'Todo ano' },
] as const;

const OPCOES_REGRA = [
  { valor: 'DIA_FIXO', rotulo: 'Todo dia …' },
  { valor: 'DIA_UTIL', rotulo: 'No …º dia útil' },
  { valor: 'ULTIMO_DIA', rotulo: 'No último dia do mês' },
] as const;

type Props = {
  /** As contas ativas. */
  contas: Conta[];
  /** Na edição, a recorrência como está: tipo, frequência, mês do ano e início ficam só para leitura. */
  recorrencia?: Recorrencia;
  enviando: boolean;
  erro: Error | null;
  textoBotao: string;
  aoEnviar: (dados: DadosNovaRecorrencia, aoErro: (erro: Error) => void) => void;
};

function valoresIniciais(contas: Conta[], recorrencia?: Recorrencia): FormRecorrencia {
  if (recorrencia) {
    return {
      tipo: recorrencia.tipo,
      nome: recorrencia.nome,
      // A pessoa vê o valor positivo; o sinal vem do tipo
      valor: valorParaDigitar(recorrencia.valor),
      contaId: recorrencia.conta?.id ?? '',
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
    // Com mais de uma conta, nenhuma vem escolhida: a recorrência na conta errada passaria despercebida
    contaId: contas.length === 1 ? contas[0].id : '',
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
  contas,
  recorrencia,
  enviando,
  erro,
  textoBotao,
  aoEnviar,
}: Props) {
  const editando = recorrencia !== undefined;
  const {
    register,
    handleSubmit,
    setError,
    setValue,
    control,
    formState: { errors },
  } = useForm<FormRecorrencia>({
    resolver: zodResolver(esquemaRecorrencia),
    defaultValues: valoresIniciais(contas, recorrencia),
  });

  const [tipo, frequencia, tipoRegra, mesDoAno, numeroRegra, inicio] = useWatch({
    control,
    name: ['tipo', 'frequencia', 'tipoRegra', 'mesDoAno', 'numeroRegra', 'inicio'],
  });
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
        <Campo rotulo="Tipo" value={ROTULOS_TIPO[recorrencia.tipo]} readOnly />
      ) : (
        <GrupoOpcoes
          legenda="Tipo"
          opcoes={[...OPCOES_TIPO]}
          // Categoria é de um tipo só: ao trocar o tipo, a escolhida deixa de valer
          registro={register('tipo', { onChange: () => setValue('categoriaId', '') })}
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
      <CampoSelecao
        rotulo="Conta"
        opcoes={opcoesDeConta(contas, recorrencia?.conta ?? null)}
        erro={errors.contaId?.message}
        {...register('contaId')}
      />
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
        <Campo
          rotulo="Frequência"
          value={
            recorrencia.frequencia === 'ANUAL' && recorrencia.mesDoAno
              ? `Todo ano, em ${nomeDoMes(recorrencia.mesDoAno)}`
              : 'Todo mês'
          }
          readOnly
        />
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

      <GrupoOpcoes
        legenda="Quando cai"
        opcoes={[...OPCOES_REGRA]}
        registro={register('tipoRegra')}
      />
      {tipoRegra === 'DIA_FIXO' && (
        <Campo
          rotulo="Dia do mês"
          inputMode="numeric"
          placeholder="Ex.: 10"
          dica="Em mês mais curto, cai no último dia."
          erro={errors.numeroRegra?.message}
          {...register('numeroRegra')}
        />
      )}
      {tipoRegra === 'DIA_UTIL' && (
        <Campo
          rotulo="Qual dia útil"
          inputMode="numeric"
          placeholder="Ex.: 5"
          erro={errors.numeroRegra?.message}
          {...register('numeroRegra')}
        />
      )}
      <p role="note" className="text-sm text-texto-suave">
        {fraseDoAjuste(tipo, tipoRegra)}
      </p>

      {editando ? (
        <Campo
          rotulo="Início"
          value={formatarMes(recorrencia.inicio)}
          readOnly
          dica="Tipo, frequência e início não mudam. Para trocar, encerre esta recorrência e crie outra."
        />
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
