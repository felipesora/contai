import { useState } from 'react';
import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { GrupoOpcoes } from '@/components/form/GrupoOpcoes';
import { AvisoReferencia } from '@/components/ui/AvisoReferencia';
import { Alerta } from '@/components/ui/Alerta';
import type { Cartao } from '@/api/cartoes';
import type { DadosNovaCompra, ItemDaFatura } from '@/features/cartao/api/faturas';
import {
  esquemaCompraForm,
  paraApi,
  parcelasDigitadas,
  valoresDaCompra,
  type Estorno,
  type FormCompra,
} from '@/features/cartao/lib/esquemasCompra';
import {
  avisoDasAnteriores,
  dicaDoEstorno,
  textoDasParcelas,
} from '@/features/cartao/lib/textosFatura';
import { useCategorias } from '@/hooks/useCategorias';
import { useFaturaDaCompra } from '@/hooks/useFaturaDaCompra';
import { avisoDeLimite } from '@/lib/avisoDeSaldo';
import { hojeIso } from '@/lib/datas';
import { recebeCompras, textoDoDestino, textoQueNaoRecebe, venceEm } from '@/lib/destinoDaCompra';
import { lerValorDigitado, negar } from '@/lib/dinheiro';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';
import { dataAteHoje } from '@/lib/esquemasDeCampo';
import { formatarMes, type Mes } from '@/lib/mes';
import { opcoesDeCategoriaDoLancamento } from '@/lib/opcoesDeCategoria';

const CAMPOS_DO_BACKEND = ['valor', 'parcelas', 'data', 'descricao'] as const;

const OPCOES_TIPO = [
  { valor: 'COMPRA', rotulo: 'Compra' },
  { valor: 'ESTORNO', rotulo: 'Estorno' },
];

type Props = {
  cartao: Pick<Cartao, 'id' | 'limiteDisponivel'>;
  /** Na edição, a compra como está na fatura; o tipo não muda. */
  item?: ItemDaFatura;
  /** Na criação, pelo "Registrar estorno" de uma compra. */
  estorno?: Estorno;
  enviando: boolean;
  erro: Error | null;
  textoBotao: string;
  aoEnviar: (dados: DadosNovaCompra, aoErro: (erro: Error) => void) => void;
};

/** Compra ou estorno: o mesmo formulário cria e edita. */
export function FormularioCompra({
  cartao,
  item,
  estorno,
  enviando,
  erro,
  textoBotao,
  aoEnviar,
}: Props) {
  const inicial = valoresDaCompra(item, estorno);
  const {
    register,
    handleSubmit,
    setError,
    setValue,
    control,
    formState: { errors },
  } = useForm<FormCompra>({
    // O esquema muda com a fatura da data; o React Hook Form relê esta função a cada render
    resolver: (valores, contexto, opcoes) =>
      zodResolver(esquemaCompraForm({ exigeFatura }))(valores, contexto, opcoes),
    defaultValues: inicial,
  });
  const [escolhendo, setEscolhendo] = useState(false);
  const [tipo, valor, parcelas, data, mesFatura] = useWatch({
    control,
    name: ['tipo', 'valor', 'parcelas', 'data', 'mesFatura'],
  });

  const destino = useFaturaDaCompra(cartao.id, dataAteHoje.safeParse(data).success ? data : null);
  const sugerida = destino.data?.sugerida;
  const opcoes = destino.data?.opcoes ?? [];
  // Já paga ou antes da primeira do cartão: pela data, a compra não é aceita
  const exigeFatura = destino.data !== undefined && !recebeCompras(destino.data);

  const categorias = useCategorias();
  const divisao = parcelasDigitadas({ tipo, valor, parcelas });
  const ehCompra = tipo === 'COMPRA';
  const emAndamento = item !== undefined && item.parcelasAnteriores > 0;
  // Ao salvar, o limite recarrega já com esta compra: o aviso contaria o valor duas vezes
  const avisoLimite = ehCompra
    ? avisoDeLimite(
        cartao.limiteDisponivel,
        lerValorDigitado(valor),
        item && negar(item.valorDaCompra),
      )
    : null;

  /** A fatura escolhida vale para a data em que foi escolhida. */
  const aoTrocarData = (nova: string) => {
    setValue('mesFatura', nova === inicial.data ? inicial.mesFatura : '');
    setEscolhendo(false);
  };

  const enviar = handleSubmit((form) =>
    aoEnviar(paraApi(form), (erroApi) =>
      aplicarErrosDoBackend(erroApi, setError, CAMPOS_DO_BACKEND),
    ),
  );

  const mostrarErroGeral = erro !== null && errosDeCampo(erro, CAMPOS_DO_BACKEND).length === 0;

  return (
    <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
      {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(erro)}</Alerta>}

      {item ? (
        <p className="text-sm text-texto-suave">
          <span className="font-semibold text-texto">{ehCompra ? 'Compra' : 'Estorno'}</span> · o
          tipo não muda; para trocar, exclua e registre de novo.
        </p>
      ) : (
        <GrupoOpcoes legenda="Tipo" opcoes={OPCOES_TIPO} registro={register('tipo')} />
      )}

      {emAndamento && (
        <AvisoReferencia>{avisoDasAnteriores(item.parcelasAnteriores)}</AvisoReferencia>
      )}

      <Campo
        rotulo={ehCompra ? 'Valor total da compra' : 'Valor do estorno'}
        inputMode="decimal"
        placeholder="0,00"
        dica={
          ehCompra
            ? emAndamento
              ? 'O total do que faltava, e não o da parcela.'
              : 'O valor inteiro, e não o da parcela.'
            : estorno?.compra && dicaDoEstorno(estorno.compra)
        }
        erro={errors.valor?.message}
        {...register('valor')}
      />
      {ehCompra && (
        <Campo
          rotulo="Em quantas parcelas"
          inputMode="numeric"
          dica={
            divisao ? textoDasParcelas(divisao.valor, divisao.parcelas) : 'À vista é 1 parcela.'
          }
          erro={errors.parcelas?.message}
          {...register('parcelas')}
        />
      )}
      {avisoLimite && !enviando && <AvisoReferencia>{avisoLimite}</AvisoReferencia>}
      <Campo
        rotulo="Data"
        type="date"
        max={hojeIso()}
        erro={errors.data?.message}
        {...register('data', { onChange: (e) => aoTrocarData(e.target.value) })}
      />

      <FaturaDestino
        destino={destino}
        escolhida={mesFatura ? (mesFatura as Mes) : null}
        parcelas={divisao?.parcelas ?? 1}
        exigeFatura={exigeFatura}
        escolhendo={escolhendo}
        aoEscolher={() => setEscolhendo(true)}
      />
      {sugerida && (escolhendo || exigeFatura) && (
        <CampoSelecao
          rotulo="Fatura"
          opcoes={[
            exigeFatura
              ? { valor: '', rotulo: 'Escolha a fatura' }
              : { valor: '', rotulo: `Pela data: ${formatarMes(sugerida.mesReferencia)}` },
            // A escolhida antes pode estar longe da data, e mesmo assim vale enquanto a data não muda
            ...(inicial.mesFatura && !opcoes.some((o) => o.mesReferencia === inicial.mesFatura)
              ? [{ valor: inicial.mesFatura, rotulo: formatarMes(inicial.mesFatura as Mes) }]
              : []),
            ...opcoes
              .filter((o) => o.mesReferencia !== sugerida.mesReferencia)
              .map((o) => ({
                valor: o.mesReferencia,
                rotulo: `${formatarMes(o.mesReferencia)}, ${venceEm(o)}`,
              })),
          ]}
          erro={errors.mesFatura?.message}
          {...register('mesFatura')}
        />
      )}

      <CampoSelecao
        rotulo="Categoria"
        // De despesa também no estorno: ele diminui o gasto da categoria, e não é uma receita
        opcoes={opcoesDeCategoriaDoLancamento('DESPESA', categorias.data, item?.categoria ?? null)}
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
        placeholder="Ex.: Tênis"
        erro={errors.descricao?.message}
        {...register('descricao')}
      />

      <BotaoEnviar enviando={enviando} textoEnviando="Salvando…">
        {textoBotao}
      </BotaoEnviar>
    </form>
  );
}

type PropsDestino = {
  destino: ReturnType<typeof useFaturaDaCompra>;
  escolhida: Mes | null;
  parcelas: number;
  exigeFatura: boolean;
  escolhendo: boolean;
  aoEscolher: () => void;
};

/** Em que fatura a compra cai: a da data, que o backend calcula, ou a que a pessoa escolheu. */
function FaturaDestino({
  destino,
  escolhida,
  parcelas,
  exigeFatura,
  escolhendo,
  aoEscolher,
}: PropsDestino) {
  if (destino.isError) {
    return (
      <p role="status" className="text-sm text-alerta">
        Não foi possível buscar a fatura. {!escolhida && 'Ao salvar, ela é escolhida pela data.'}
      </p>
    );
  }
  if (!destino.data) return null;

  const { sugerida, opcoes } = destino.data;
  const daEscolhida = opcoes.find((o) => o.mesReferencia === escolhida);
  if (exigeFatura && !escolhida) {
    return (
      <p role="status" className="rounded-campo bg-alerta-fundo p-3 text-sm text-alerta">
        {textoQueNaoRecebe(sugerida)} {opcoes.length > 0 ? 'Escolha outra.' : 'Confira a data.'}
      </p>
    );
  }
  return (
    <div role="status" className="space-y-1 rounded-campo bg-marca-fundo p-3 text-sm text-marca">
      <p className="font-medium">
        {escolhida && !daEscolhida
          ? `Continua na fatura de ${formatarMes(escolhida)}.`
          : textoDoDestino(daEscolhida ?? sugerida, parcelas)}
      </p>
      {!escolhendo && !exigeFatura && (
        <button type="button" className="font-semibold underline" onClick={aoEscolher}>
          Escolher outra fatura
        </button>
      )}
    </div>
  );
}
