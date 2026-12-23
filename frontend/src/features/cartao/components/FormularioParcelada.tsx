import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import type { Cartao } from '@/api/cartoes';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { Alerta } from '@/components/ui/Alerta';
import { AvisoReferencia } from '@/components/ui/AvisoReferencia';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import type { DadosCompraEmAndamento } from '@/features/cartao/api/faturas';
import { CamposDaParcelada } from '@/features/cartao/components/CamposDaParcelada';
import { ResumoDaParcelada } from '@/features/cartao/components/ResumoDaParcelada';
import {
  esquemaParcelada,
  estaIncluida,
  faturaAtualDoCartao,
  oQueFalta,
  paraParcelada,
  PARCELADA_VAZIA,
  primeiraFatura,
  recebeCompras,
  type FormParcelada,
} from '@/features/cartao/lib/esquemasParcelada';
import { useCategorias } from '@/hooks/useCategorias';
import { useFaturaDaCompra } from '@/hooks/useFaturaDaCompra';
import { avisoDeLimite } from '@/lib/avisoDeSaldo';
import { hojeIso } from '@/lib/datas';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';
import { formatarMes } from '@/lib/mes';
import { opcoesDeCategoriaDoLancamento } from '@/lib/opcoesDeCategoria';

const CAMPOS_DO_BACKEND = ['valorTotal', 'parcelas', 'pagas', 'descricao'] as const;

type Props = {
  cartao: Pick<Cartao, 'id' | 'limiteDisponivel'>;
  enviando: boolean;
  erro: Error | null;
  aoEnviar: (dados: DadosCompraEmAndamento, aoErro: (erro: Error) => void) => void;
};

/** Pergunta o que a pessoa sabe da compra e mostra o que o app vai criar. */
export function FormularioParcelada({ cartao, enviando, erro, aoEnviar }: Props) {
  const {
    register,
    handleSubmit,
    setError,
    control,
    formState: { errors },
  } = useForm<FormParcelada>({
    resolver: zodResolver(esquemaParcelada),
    defaultValues: { ...PARCELADA_VAZIA, categoriaId: '' },
  });
  const valores = useWatch({ control }) as FormParcelada;

  const destino = useFaturaDaCompra(cartao.id, hojeIso());
  // Com erro ao buscar de novo, a resposta antiga continua em `data`, e pode não valer mais
  const atual = destino.isSuccess ? faturaAtualDoCartao(destino.data) : null;
  const primeira = atual && primeiraFatura(atual.mes, estaIncluida(atual, valores));
  const recebe = Boolean(primeira && recebeCompras(destino.data?.opcoes ?? [], primeira));
  const falta = atual && oQueFalta(valores, estaIncluida(atual, valores));
  const podeSalvar = recebe && falta?.faltam !== 0;

  const categorias = useCategorias();
  const avisoLimite = avisoDeLimite(cartao.limiteDisponivel, falta?.total ?? null);

  const enviar = handleSubmit((form) => {
    if (!atual || !podeSalvar) return;
    aoEnviar(
      { ...paraParcelada(form, atual), categoriaId: form.categoriaId || null },
      (erroApi) => {
        aplicarErrosDoBackend(erroApi, setError, CAMPOS_DO_BACKEND);
        // A fatura atual pode ter fechado com a tela aberta: sem buscar de novo, a API recusaria sempre
        void destino.refetch();
      },
    );
  });

  const mostrarErroGeral = erro !== null && errosDeCampo(erro, CAMPOS_DO_BACKEND).length === 0;

  return (
    <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
      {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(erro)}</Alerta>}

      <CamposDaParcelada registrar={register} erros={errors} valores={valores} atual={atual} />

      {destino.isPending && <Carregando texto="Buscando a fatura atual…" />}
      {destino.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível buscar a fatura atual, e sem ela não dá para salvar: ${mensagemErro(destino.error)}`}
          aoTentarDeNovo={() => destino.refetch()}
        />
      )}
      {primeira && !recebe && (
        <Alerta tipo="erro">
          {`A fatura de ${formatarMes(primeira)} não recebe mais compras, e as parcelas começariam nela.`}
        </Alerta>
      )}
      {atual && primeira && recebe && !atual.pergunta && (
        <p className="text-sm text-texto-suave">
          A fatura de {formatarMes(atual.mes)} não recebe mais compras. As parcelas começam na de{' '}
          {formatarMes(primeira)}.
        </p>
      )}

      <CampoSelecao
        rotulo="Categoria"
        opcoes={opcoesDeCategoriaDoLancamento('DESPESA', categorias.data, null)}
        dica={
          categorias.isError
            ? 'Não foi possível carregar as categorias. Dá para salvar assim mesmo.'
            : undefined
        }
        erro={errors.categoriaId?.message}
        {...register('categoriaId')}
      />

      {atual && recebe && <ResumoDaParcelada valores={valores} atual={atual} />}
      {/* Ao salvar, o limite recarrega já com esta compra: o aviso contaria o valor duas vezes */}
      {avisoLimite && !enviando && <AvisoReferencia>{avisoLimite}</AvisoReferencia>}

      <BotaoEnviar enviando={enviando} textoEnviando="Salvando…" disabled={!podeSalvar}>
        Salvar
      </BotaoEnviar>
    </form>
  );
}
