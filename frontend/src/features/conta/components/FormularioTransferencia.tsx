import { useEffect } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { Alerta } from '@/components/ui/Alerta';
import type { Conta } from '@/api/contas';
import type { Lancamento } from '@/features/conta/api/contas';
import { AvisoReferencia } from '@/components/ui/AvisoReferencia';
import {
  esquemaNovaTransferencia,
  type FormNovaTransferencia,
} from '@/features/conta/lib/esquemasConta';
import { AVISO_LANCAMENTO_ANTERIOR, posicaoNaReferencia } from '@/lib/referenciaDaConta';
import { contasDaTransferencia, type ModoTransferencia } from '@/features/conta/lib/regrasConta';
import { avisoDeSaldo } from '@/lib/avisoDeSaldo';
import { hojeIso } from '@/lib/datas';
import {
  ehNegativo,
  lerValorDigitado,
  negar,
  valorParaDigitar,
  type ValorApi,
} from '@/lib/dinheiro';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';

const CAMPOS_DO_BACKEND = [
  'contaOrigemId',
  'contaDestinoId',
  'valor',
  'data',
  'descricao',
] as const;

export type ValoresTransferencia = {
  contaOrigemId: string;
  contaDestinoId: string;
  /** Sempre positivo: o quanto sai da origem e entra no destino. */
  valor: ValorApi;
  data: string;
  descricao: string | null;
};

type Props = {
  /**
   * A conta de onde se abriu a tela: vem como origem, e o destino, como a primeira outra. Sem ela (tela
   * Lançamentos), cada campo começa vazio, a não ser que só tenha uma opção.
   */
  conta?: Conta;
  contas: Conta[];
  /** Investimento: sai de conta comum e vai para conta de investimento. */
  modo?: ModoTransferencia;
  /** Na edição, a linha desta conta; origem e destino ficam só para leitura. */
  linha?: Lancamento;
  enviando: boolean;
  erro: Error | null;
  textoBotao: string;
  textoEnviando: string;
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
  modo = 'transferencia',
  linha,
  enviando,
  erro,
  textoBotao,
  textoEnviando,
  aoEnviar,
}: Props) {
  const naEdicao = conta && linha ? pontas(conta, linha) : null;
  const { origem, destino } = contasDaTransferencia(contas, modo);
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
      contaOrigemId: naEdicao?.origem.id ?? conta?.id ?? unicaOuNenhuma(origem),
      contaDestinoId:
        naEdicao?.destino.id ??
        (conta ? (contas.find((c) => c.id !== conta.id)?.id ?? '') : unicaOuNenhuma(destino)),
      valor: linha ? valorParaDigitar(linha.valor) : '',
      data: linha?.data ?? hojeIso(),
      descricao: linha?.descricao ?? '',
    },
  });

  // Trocar entre transferência e investimento muda as opções: a conta que saiu delas não pode continuar
  // escolhida por baixo do select. Valor, data e descrição ficam.
  const idsOrigem = origem.map((c) => c.id).join();
  const idsDestino = destino.map((c) => c.id).join();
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
      }
    }
  }, [editando, idsOrigem, idsDestino, getValues, setValue]);

  // Antes da data de referência de qualquer das duas contas, a transferência só entra no histórico dela.
  const [valor, data, origemId, destinoId] = useWatch({
    control,
    name: ['valor', 'data', 'contaOrigemId', 'contaDestinoId'],
  });
  const envolvidas = contas.filter((c) => c.id === origemId || c.id === destinoId);
  const antesDaReferencia =
    Boolean(data) &&
    envolvidas.some((c) => posicaoNaReferencia(data, c.dataReferencia) === 'antes');

  // `contas` só tem as ativas: a origem arquivada fica sem aviso, e a API recusa a edição dela
  const contaOrigem = contas.find((c) => c.id === origemId);
  // Aberta pela conta de destino, a linha não diz se a saída já estava no saldo da origem
  const linhaDaOrigem = linha && ehNegativo(linha.valor);
  const semResposta =
    linha !== undefined &&
    !linhaDaOrigem &&
    [linha.data, data].includes(contaOrigem?.dataReferencia ?? '');
  // A edição mantém a resposta gravada; na criação, a transferência conta como fora do saldo informado
  const jaEstavaNoSaldo = linhaDaOrigem ? linha.incluidoNoSaldoInicial : false;
  // Some ao salvar: o saldo recarrega já com o valor antes de a tela fechar, e o aviso o contaria duas vezes
  const avisoSaldo =
    contaOrigem && origemId !== destinoId && !semResposta
      ? avisoDeSaldo(
          contaOrigem,
          { valor: lerValorDigitado(valor), data, jaEstavaNoSaldo },
          linha && {
            valor: linhaDaOrigem ? negar(linha.valor) : linha.valor,
            data: linha.data,
            jaEstavaNoSaldo,
          },
        )
      : null;

  const enviar = handleSubmit((form) =>
    aoEnviar(
      {
        contaOrigemId: form.contaOrigemId,
        contaDestinoId: form.contaDestinoId,
        valor: lerValorDigitado(form.valor)!,
        data: form.data,
        descricao: form.descricao.trim() || null,
      },
      (erroApi) => aplicarErrosDoBackend(erroApi, setError, CAMPOS_DO_BACKEND),
    ),
  );

  const mostrarErroGeral = erro !== null && errosDeCampo(erro, CAMPOS_DO_BACKEND).length === 0;
  const opcoes = (lista: Conta[]) => [
    ...(conta || lista.length === 1 ? [] : [{ valor: '', rotulo: 'Escolha a conta' }]),
    ...lista.map((c) => ({ valor: c.id, rotulo: c.nome })),
  ];

  return (
    <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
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
            opcoes={opcoes(origem)}
            erro={errors.contaOrigemId?.message}
            {...register('contaOrigemId')}
          />
          <CampoSelecao
            rotulo="Vai para"
            opcoes={opcoes(destino)}
            erro={errors.contaDestinoId?.message}
            {...register('contaDestinoId')}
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
        {...register('data')}
      />
      {antesDaReferencia && <AvisoReferencia>{AVISO_LANCAMENTO_ANTERIOR}</AvisoReferencia>}
      {avisoSaldo && !enviando && <AvisoReferencia>{avisoSaldo}</AvisoReferencia>}
      <Campo
        rotulo="Descrição (opcional)"
        placeholder="Ex.: Aplicação na reserva"
        erro={errors.descricao?.message}
        {...register('descricao')}
      />

      <BotaoEnviar enviando={enviando} textoEnviando={textoEnviando}>
        {textoBotao}
      </BotaoEnviar>
    </form>
  );
}

function unicaOuNenhuma(opcoes: Conta[]) {
  return opcoes.length === 1 ? opcoes[0].id : '';
}
