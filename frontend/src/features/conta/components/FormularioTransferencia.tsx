import { useEffect } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { GrupoOpcoes } from '@/components/form/GrupoOpcoes';
import { Alerta } from '@/components/ui/Alerta';
import type { Conta } from '@/api/contas';
import type { DadosNovaTransferencia, Lancamento } from '@/features/conta/api/contas';
import { AvisoReferencia } from '@/components/ui/AvisoReferencia';
import {
  esquemaNovaTransferencia,
  type FormNovaTransferencia,
} from '@/features/conta/lib/esquemasConta';
import {
  AVISO_LANCAMENTO_ANTERIOR,
  perguntaDaTransferencia,
  posicaoNaReferencia,
} from '@/lib/referenciaDaConta';
import { avisoDeSaldo } from '@/lib/avisoDeSaldo';
import { hojeIso } from '@/lib/datas';
import { ehNegativo, lerValorDigitado, negar, valorParaDigitar } from '@/lib/dinheiro';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';

const CAMPOS_DO_BACKEND = [
  'contaOrigemId',
  'contaDestinoId',
  'valor',
  'data',
  'descricao',
] as const;

export type ValoresTransferencia = DadosNovaTransferencia;

const OPCOES_SIM_NAO = [
  { valor: 'nao', rotulo: 'Não' },
  { valor: 'sim', rotulo: 'Sim' },
];

type Opcao = { id: string; nome: string };

type Props = {
  /**
   * A conta de onde se abriu a tela: vem como origem, e o destino, como a primeira outra. Sem ela (tela
   * Lançamentos), cada campo começa vazio, a não ser que só tenha uma opção.
   */
  conta?: Conta;
  contas: Conta[];
  /** Investimento: para onde o dinheiro vai, no lugar das contas. O produto não tem pergunta nem aviso de saldo. */
  produtos?: Opcao[];
  /** Na edição, a linha desta conta; origem e destino ficam só para leitura. */
  linha?: Lancamento;
  /** Na edição, a linha da outra conta, com a resposta gravada nela. Falta se a conta está arquivada. */
  outraLinha?: Lancamento;
  enviando: boolean;
  erro: Error | null;
  textoBotao: string;
  textoEnviando: string;
  /** A cada mudança no formulário, para a recusa anterior sair da tela. */
  aoMudar?: () => void;
  aoEnviar: (valores: ValoresTransferencia, aoErro: (erro: Error) => void) => void;
};

/** A outra conta pode estar arquivada: aí ela não está em `contas`, mas o nome vem na linha. */
const OUTRA_CONTA = 'outra';

function pontas(conta: Conta, linha: Lancamento) {
  const outra = {
    id: linha.outraConta?.id ?? OUTRA_CONTA,
    nome: linha.outraConta?.nome ?? 'outra conta',
  };
  return ehNegativo(linha.valor)
    ? { origem: { id: conta.id, nome: conta.nome }, destino: outra }
    : { origem: outra, destino: { id: conta.id, nome: conta.nome } };
}

/** O mesmo formulário cria e edita. */
export function FormularioTransferencia({
  conta,
  contas,
  produtos,
  linha,
  outraLinha,
  enviando,
  erro,
  textoBotao,
  textoEnviando,
  aoMudar,
  aoEnviar,
}: Props) {
  const naEdicao = conta && linha ? pontas(conta, linha) : null;
  const [saida, entrada] =
    linha && ehNegativo(linha.valor) ? [linha, outraLinha] : [outraLinha, linha];
  const destinos: Opcao[] = produtos ?? contas;
  const {
    register,
    handleSubmit,
    setError,
    getValues,
    setValue,
    control,
    formState: { errors },
  } = useForm<FormNovaTransferencia>({
    resolver: zodResolver(esquemaNovaTransferencia),
    defaultValues: {
      contaOrigemId: naEdicao?.origem.id ?? conta?.id ?? unicaOuNenhuma(contas),
      contaDestinoId:
        naEdicao?.destino.id ??
        (conta ? (contas.find((c) => c.id !== conta.id)?.id ?? '') : unicaOuNenhuma(destinos)),
      valor: linha ? valorParaDigitar(linha.valor) : '',
      data: linha?.data ?? hojeIso(),
      descricao: linha?.descricao ?? '',
      jaSaiuDaOrigem: respostaInicial(saida, saida?.data),
      jaEntrouNoDestino: respostaInicial(entrada, entrada?.data),
    },
  });

  // Trocar entre transferência e investimento muda as opções: o que saiu delas não pode continuar
  // escolhida por baixo do select. Valor, data e descrição ficam.
  const idsOrigem = contas.map((c) => c.id).join();
  const idsDestino = destinos.map((c) => c.id).join();
  const editando = naEdicao !== null;
  useEffect(() => {
    if (editando) return;
    const campos = [
      ['contaOrigemId', idsOrigem],
      ['contaDestinoId', idsDestino],
    ] as const;
    for (const [campo, ids] of campos) {
      const validos = ids ? ids.split(',') : [];
      if (!validos.includes(getValues(campo))) {
        setValue(campo, validos.length === 1 ? validos[0] : '');
        setValue(campo === 'contaOrigemId' ? 'jaSaiuDaOrigem' : 'jaEntrouNoDestino', 'nao');
      }
    }
  }, [editando, idsOrigem, idsDestino, getValues, setValue]);

  // Antes da data de referência de qualquer das duas contas, a transferência só entra no histórico dela.
  const [valor, data, origemId, destinoId, jaSaiuDaOrigem] = useWatch({
    control,
    name: ['valor', 'data', 'contaOrigemId', 'contaDestinoId', 'jaSaiuDaOrigem'],
  });
  const envolvidas = contas.filter((c) => c.id === origemId || c.id === destinoId);
  const antesDaReferencia =
    Boolean(data) &&
    envolvidas.some((c) => posicaoNaReferencia(data, c.dataReferencia) === 'antes');

  // `contas` só tem as ativas: a arquivada fica sem pergunta nem aviso, e a API recusa a edição dela
  const contaOrigem = contas.find((c) => c.id === origemId);
  const contaDestino = contas.find((c) => c.id === destinoId);
  const noDiaDoSaldo = (c: Conta | undefined) =>
    c !== undefined &&
    origemId !== destinoId &&
    posicaoNaReferencia(data, c.dataReferencia) === 'mesmoDia';
  // Some ao salvar: o saldo recarrega já com o valor antes de a tela fechar, e o aviso o contaria duas vezes
  const avisoSaldo =
    contaOrigem && origemId !== destinoId
      ? avisoDeSaldo(
          contaOrigem,
          { valor: lerValorDigitado(valor), data, jaEstavaNoSaldo: jaSaiuDaOrigem === 'sim' },
          saida && {
            valor: negar(saida.valor),
            data: saida.data,
            jaEstavaNoSaldo: saida.incluidoNoSaldoInicial,
          },
        )
      : null;

  // A resposta vale para uma conta e uma data. Trocou uma delas, volta para a gravada, se for a mesma data, ou "Não"
  const refazerPerguntas = (novaData: string) => {
    setValue('jaSaiuDaOrigem', respostaInicial(saida, novaData));
    setValue('jaEntrouNoDestino', respostaInicial(entrada, novaData));
  };

  const enviar = handleSubmit((form) =>
    aoEnviar(
      {
        contaOrigemId: form.contaOrigemId,
        contaDestinoId: form.contaDestinoId,
        valor: lerValorDigitado(form.valor)!,
        data: form.data,
        descricao: form.descricao.trim() || null,
        incluidoNoSaldoDaOrigem: noDiaDoSaldo(contaOrigem)
          ? respostaParaEnviar(form.jaSaiuDaOrigem, form.data, saida)
          : undefined,
        incluidoNoSaldoDoDestino: noDiaDoSaldo(contaDestino)
          ? respostaParaEnviar(form.jaEntrouNoDestino, form.data, entrada)
          : undefined,
      },
      (erroApi) => aplicarErrosDoBackend(erroApi, setError, CAMPOS_DO_BACKEND),
    ),
  );

  const mostrarErroGeral = erro !== null && errosDeCampo(erro, CAMPOS_DO_BACKEND).length === 0;
  const opcoes = (lista: Opcao[], escolha: string) => [
    ...(conta || lista.length === 1 ? [] : [{ valor: '', rotulo: escolha }]),
    ...lista.map((c) => ({ valor: c.id, rotulo: c.nome })),
  ];

  return (
    <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar} onChange={aoMudar}>
      {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(erro)}</Alerta>}

      {naEdicao ? (
        <dl className="grid grid-cols-2 gap-3 rounded-campo border border-borda bg-superficie p-4 text-sm">
          <div>
            <dt className="text-texto-suave">Sai de</dt>
            <dd className="font-semibold">{naEdicao.origem.nome}</dd>
          </div>
          <div>
            <dt className="text-texto-suave">Vai para</dt>
            <dd className="font-semibold">{naEdicao.destino.nome}</dd>
          </div>
          <p className="col-span-2 text-texto-suave">
            As contas não mudam; para trocar, exclua e crie outra transferência.
          </p>
        </dl>
      ) : (
        <>
          <CampoSelecao
            rotulo="Sai de"
            opcoes={opcoes(contas, 'Escolha a conta')}
            erro={errors.contaOrigemId?.message}
            {...register('contaOrigemId', { onChange: () => setValue('jaSaiuDaOrigem', 'nao') })}
          />
          <CampoSelecao
            rotulo="Vai para"
            opcoes={opcoes(destinos, produtos ? 'Escolha o produto' : 'Escolha a conta')}
            erro={
              produtos && errors.contaDestinoId
                ? 'Escolha o produto.'
                : errors.contaDestinoId?.message
            }
            {...register('contaDestinoId', {
              onChange: () => setValue('jaEntrouNoDestino', 'nao'),
            })}
          />
        </>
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
        {...register('data', { onChange: (e) => refazerPerguntas(e.target.value) })}
      />
      {antesDaReferencia && <AvisoReferencia>{AVISO_LANCAMENTO_ANTERIOR}</AvisoReferencia>}
      {contaOrigem && noDiaDoSaldo(contaOrigem) && (
        <GrupoOpcoes
          legenda={perguntaDaTransferencia(contaOrigem, 'origem')}
          opcoes={OPCOES_SIM_NAO}
          registro={register('jaSaiuDaOrigem')}
        />
      )}
      {contaDestino && noDiaDoSaldo(contaDestino) && (
        <GrupoOpcoes
          legenda={perguntaDaTransferencia(contaDestino, 'destino')}
          opcoes={OPCOES_SIM_NAO}
          registro={register('jaEntrouNoDestino')}
        />
      )}
      {avisoSaldo && !enviando && <AvisoReferencia>{avisoSaldo}</AvisoReferencia>}
      <Campo
        rotulo="Descrição (opcional)"
        placeholder="Ex.: Reserva do mês"
        erro={errors.descricao?.message}
        {...register('descricao')}
      />

      <BotaoEnviar enviando={enviando} textoEnviando={textoEnviando}>
        {textoBotao}
      </BotaoEnviar>
    </form>
  );
}

type Resposta = 'sim' | 'nao';

const respostaInicial = (gravada: Lancamento | undefined, data: string | undefined): Resposta =>
  gravada?.incluidoNoSaldoInicial && data === gravada.data ? 'sim' : 'nao';

/**
 * Sem mudança na edição, não vai nada, e a API mantém a gravada: a linha pode vir do cache, de antes de uma correção do
 * saldo, e reenviá-la desfaria a inclusão que a correção fez.
 */
function respostaParaEnviar(resposta: Resposta, data: string, gravada: Lancamento | undefined) {
  return gravada && resposta === respostaInicial(gravada, data) && data === gravada.data
    ? undefined
    : resposta === 'sim';
}

function unicaOuNenhuma(opcoes: Opcao[]) {
  return opcoes.length === 1 ? opcoes[0].id : '';
}
