import { useForm, useWatch } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import type { Cartao } from '@/api/cartoes';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { GrupoOpcoes } from '@/components/form/GrupoOpcoes';
import { Alerta } from '@/components/ui/Alerta';
import { AvisoReferencia } from '@/components/ui/AvisoReferencia';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import type { DadosNovaCompra } from '@/features/cartao/api/faturas';
import {
  esquemaParcelada,
  inicioDasParcelas,
  paraCompra,
  parceladaDigitada,
  PARCELADA_VAZIA,
  type FormParcelada,
} from '@/features/cartao/lib/esquemasParcelada';
import { resumoDaParcelada } from '@/features/cartao/lib/textosFatura';
import { useCategorias } from '@/hooks/useCategorias';
import { useFaturaDaCompra } from '@/hooks/useFaturaDaCompra';
import { avisoDeLimite } from '@/lib/avisoDeSaldo';
import { hojeIso } from '@/lib/datas';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';
import { formatarMes, nomeDoMesDe } from '@/lib/mes';
import { opcoesDeCategoriaDoLancamento } from '@/lib/opcoesDeCategoria';

const CAMPOS_DO_BACKEND = ['valor', 'descricao'] as const;

const SIM_OU_NAO = [
  { valor: 'SIM', rotulo: 'Sim' },
  { valor: 'NAO', rotulo: 'Não' },
];

type Props = {
  cartao: Pick<Cartao, 'id' | 'limiteDisponivel'>;
  enviando: boolean;
  erro: Error | null;
  aoEnviar: (dados: DadosNovaCompra, aoErro: (erro: Error) => void) => void;
};

/** Pergunta o valor da parcela e quantas faltam, e monta a compra com o total e a fatura certa. */
export function FormularioParcelada({ cartao, enviando, erro, aoEnviar }: Props) {
  const {
    register,
    handleSubmit,
    setError,
    control,
    formState: { errors },
  } = useForm<FormParcelada>({
    resolver: zodResolver(esquemaParcelada),
    defaultValues: PARCELADA_VAZIA,
  });
  const [valor, faltam, jaEstaNaAtual] = useWatch({
    control,
    name: ['valor', 'faltam', 'jaEstaNaAtual'],
  });

  // A mesma data na busca e no envio: a fatura mostrada é a dela
  const hoje = hojeIso();
  const destino = useFaturaDaCompra(cartao.id, hoje);
  // Com erro ao buscar de novo, a resposta antiga continua em `data`, e pode não valer mais
  const inicio = destino.isSuccess ? inicioDasParcelas(destino.data, jaEstaNaAtual) : null;
  const podeSalvar = inicio?.recebe === true;

  const categorias = useCategorias();
  const digitada = parceladaDigitada({ valor, faltam });
  const avisoLimite = avisoDeLimite(cartao.limiteDisponivel, digitada?.total ?? null);

  const enviar = handleSubmit((form) => {
    if (!inicio?.recebe) return;
    aoEnviar(paraCompra(form, inicio.primeira, hoje), (erroApi) =>
      aplicarErrosDoBackend(erroApi, setError, CAMPOS_DO_BACKEND),
    );
  });

  const mostrarErroGeral = erro !== null && errosDeCampo(erro, CAMPOS_DO_BACKEND).length === 0;

  return (
    <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
      {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(erro)}</Alerta>}

      <Campo
        rotulo="Descrição (opcional)"
        placeholder="Ex.: Geladeira"
        erro={errors.descricao?.message}
        {...register('descricao')}
      />
      <Campo
        rotulo="Valor da parcela"
        inputMode="decimal"
        placeholder="0,00"
        erro={errors.valor?.message}
        {...register('valor')}
      />

      {destino.isPending && <Carregando texto="Buscando a fatura atual…" />}
      {destino.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível buscar a fatura atual, e sem ela não dá para salvar: ${mensagemErro(destino.error)}`}
          aoTentarDeNovo={() => destino.refetch()}
        />
      )}
      {inicio?.pergunta && (
        <GrupoOpcoes
          legenda={`A parcela da fatura de ${formatarMes(inicio.atual)} já está no app?`}
          opcoes={SIM_OU_NAO}
          dica="Também é Sim se você somou essa parcela no valor inicial da fatura."
          registro={register('jaEstaNaAtual')}
        />
      )}
      {inicio && !inicio.recebe && (
        <Alerta tipo="erro">
          {`A fatura de ${formatarMes(inicio.primeira)} não recebe mais compras, e as parcelas começariam nela.`}
        </Alerta>
      )}
      {inicio?.recebe && !inicio.pergunta && (
        <p className="text-sm text-texto-suave">
          A fatura de {formatarMes(inicio.atual)} não recebe mais compras. As parcelas começam na de{' '}
          {formatarMes(inicio.primeira)}.
        </p>
      )}

      <Campo
        rotulo="Quantas parcelas faltam"
        inputMode="numeric"
        placeholder="Ex.: 5"
        dica={inicio ? dicaDeQuantasFaltam(inicio, jaEstaNaAtual) : undefined}
        erro={errors.faltam?.message}
        {...register('faltam')}
      />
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

      {digitada && inicio?.recebe && (
        <p
          role="status"
          className="rounded-campo bg-marca-fundo p-3 text-sm font-medium text-marca"
        >
          {resumoDaParcelada(digitada, inicio.primeira)}
        </p>
      )}
      {/* Ao salvar, o limite recarrega já com esta compra: o aviso contaria o valor duas vezes */}
      {avisoLimite && !enviando && <AvisoReferencia>{avisoLimite}</AvisoReferencia>}

      <BotaoEnviar enviando={enviando} textoEnviando="Salvando…" disabled={!podeSalvar}>
        Salvar
      </BotaoEnviar>
    </form>
  );
}

function dicaDeQuantasFaltam(
  { atual, pergunta, primeira }: ReturnType<typeof inicioDasParcelas>,
  jaEstaNaAtual: FormParcelada['jaEstaNaAtual'],
): string {
  if (!pergunta) return `Conte a partir da de ${nomeDoMesDe(primeira)}.`;
  const mes = nomeDoMesDe(atual);
  return jaEstaNaAtual === 'SIM' ? `Não conte a de ${mes}.` : `Conte a de ${mes}.`;
}
