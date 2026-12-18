import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import type { Categoria } from '@/api/categorias';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { Alerta } from '@/components/ui/Alerta';
import type { Conta, Lancamento } from '@/features/conta/api/contas';
import { AvisoReferencia } from '@/features/conta/components/AvisoReferencia';
import { GrupoOpcoes } from '@/features/conta/components/GrupoOpcoes';
import { esquemaNovoLancamento, type FormNovoLancamento } from '@/features/conta/lib/esquemasConta';
import {
  AVISO_LANCAMENTO_ANTERIOR,
  perguntaMesmoDia,
  posicaoNaReferencia,
} from '@/features/conta/lib/regrasConta';
import { useCategorias } from '@/hooks/useCategorias';
import { hojeIso } from '@/lib/datas';
import { lerValorDigitado, negar, valorParaDigitar, type ValorApi } from '@/lib/dinheiro';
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

export type ValoresLancamento = {
  tipo: 'RECEITA' | 'DESPESA';
  /** Já com o sinal do tipo (ADR 0022). */
  valor: ValorApi;
  data: string;
  descricao: string | null;
  /** Null é "Sem categoria". */
  categoriaId: string | null;
  incluidoNoSaldoInicial: boolean;
};

const SEM_CATEGORIA = { valor: '', rotulo: 'Sem categoria' };

type Props = {
  conta: Conta;
  /** Na edição, o lançamento como está; o tipo fica só para leitura. */
  lancamento?: Lancamento;
  enviando: boolean;
  erro: Error | null;
  textoBotao: string;
  aoEnviar: (valores: ValoresLancamento, aoErro: (erro: Error) => void) => void;
};

/** Receita ou despesa: o mesmo formulário cria e edita. */
export function FormularioLancamento({
  conta,
  lancamento,
  enviando,
  erro,
  textoBotao,
  aoEnviar,
}: Props) {
  const tipoInicial = lancamento?.tipo === 'RECEITA' ? 'RECEITA' : 'DESPESA';
  const {
    register,
    handleSubmit,
    setError,
    setValue,
    control,
    formState: { errors },
  } = useForm<FormNovoLancamento>({
    resolver: zodResolver(esquemaNovoLancamento),
    defaultValues: {
      tipo: tipoInicial,
      // A pessoa digita positivo; o sinal vem do tipo
      valor: lancamento ? valorParaDigitar(lancamento.valor) : '',
      data: lancamento?.data ?? hojeIso(),
      descricao: lancamento?.descricao ?? '',
      categoriaId: lancamento?.categoria?.id ?? '',
      jaEstavaNoSaldo: lancamento?.incluidoNoSaldoInicial ? 'sim' : 'nao',
    },
  });

  const data = useWatch({ control, name: 'data' });
  const tipo = useWatch({ control, name: 'tipo' });
  const categorias = useCategorias();
  const opcoesCategoria = opcoesDeCategoria(tipo, categorias.data, lancamento?.categoria ?? null);
  const posicao = data ? posicaoNaReferencia(data, conta.dataReferencia) : 'depois';

  const enviar = handleSubmit((form) => {
    const valor = lerValorDigitado(form.valor)!;
    const mesmoDia = posicaoNaReferencia(form.data, conta.dataReferencia) === 'mesmoDia';
    aoEnviar(
      {
        tipo: form.tipo,
        valor: form.tipo === 'DESPESA' ? negar(valor) : valor,
        data: form.data,
        descricao: form.descricao.trim() || null,
        categoriaId: form.categoriaId || null,
        // Fora do dia da referência a resposta não vale, mas na edição vai o valor atual: sem ele a API
        // assume false, e o saldo mudaria sem aviso se a data voltasse para aquele dia.
        incluidoNoSaldoInicial: mesmoDia
          ? form.jaEstavaNoSaldo === 'sim'
          : (lancamento?.incluidoNoSaldoInicial ?? false),
      },
      (erroApi) => aplicarErrosDoBackend(erroApi, setError, CAMPOS_DO_BACKEND),
    );
  });

  const mostrarErroGeral = erro !== null && errosDeCampo(erro, CAMPOS_DO_BACKEND).length === 0;

  return (
    <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
      {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(erro)}</Alerta>}

      {lancamento ? (
        <p className="text-sm text-texto-suave">
          <span className="font-semibold text-texto">
            {tipoInicial === 'RECEITA' ? 'Receita' : 'Despesa'}
          </span>{' '}
          · o tipo não muda; para trocar, exclua e crie outro lançamento.
        </p>
      ) : (
        <GrupoOpcoes
          legenda="Tipo"
          opcoes={OPCOES_TIPO}
          // Categoria é de um tipo só: ao trocar o tipo, a escolhida deixa de valer
          registro={register('tipo', { onChange: () => setValue('categoriaId', '') })}
        />
      )}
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
          legenda={perguntaMesmoDia(conta.dataReferencia)}
          opcoes={OPCOES_SIM_NAO}
          registro={register('jaEstavaNoSaldo')}
        />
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

      <Campo
        rotulo="Descrição (opcional)"
        placeholder="Ex.: Mercado"
        erro={errors.descricao?.message}
        {...register('descricao')}
      />

      <BotaoEnviar enviando={enviando} textoEnviando="Salvando…">
        {textoBotao}
      </BotaoEnviar>
    </form>
  );
}

/**
 * "Sem categoria" e as ativas do tipo. Na edição, a categoria atual entra mesmo fora das ativas: ela
 * precisa estar nas opções desde o início, para o select abrir com ela escolhida antes de a lista
 * chegar ou se a lista falhar. Com a lista carregada, estar fora das ativas quer dizer arquivada.
 */
function opcoesDeCategoria(
  tipo: 'RECEITA' | 'DESPESA',
  ativas: Categoria[] | undefined,
  atual: { id: string; nome: string } | null,
) {
  const doTipo = (ativas ?? [])
    .filter((c) => c.tipo === tipo)
    .map((c) => ({ valor: c.id, rotulo: c.nome }));
  const atualFora = atual && !doTipo.some((o) => o.valor === atual.id);
  const opcaoAtual = atualFora
    ? [{ valor: atual.id, rotulo: ativas ? `${atual.nome} (arquivada)` : atual.nome }]
    : [];
  return [SEM_CATEGORIA, ...opcaoAtual, ...doTipo];
}
