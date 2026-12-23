import { useMutation, useQuery, useQueryClient, type QueryClient } from '@tanstack/react-query';
import {
  arquivarInvestimento,
  criarInvestimento,
  desarquivarInvestimento,
  detalharInvestimento,
  editarInvestimento,
  editarValor,
  excluirInvestimento,
  excluirLancamentoAntigo,
  excluirValor,
  informarValor,
  listarInvestimentos,
  resgatar,
  type DadosEditarInvestimento,
  type DadosResgatar,
  type DadosValor,
  type ItemDoHistorico,
} from '@/features/investimento/api/investimentos';
import { CHAVES } from '@/lib/chavesConsulta';
import { invalidarDependentesDeLancamentos } from '@/lib/recarregarAposLancamento';

export function useInvestimentos() {
  return useQuery({
    queryKey: CHAVES.investimentos,
    queryFn: () => listarInvestimentos({ arquivados: false }),
  });
}

export function useInvestimentosArquivados() {
  return useQuery({
    queryKey: CHAVES.investimentosArquivados,
    queryFn: () => listarInvestimentos({ arquivados: true }),
  });
}

const chaveDoDetalhe = (produtoId: string) => [...CHAVES.investimentos, 'detalhe', produtoId];

export function useInvestimento(produtoId: string) {
  return useQuery({
    queryKey: chaveDoDetalhe(produtoId),
    queryFn: () => detalharInvestimento(produtoId),
  });
}

/** Com aplicação, cria também uma transferência: recarrega tudo que depende de lançamentos. */
export function useCriarInvestimento() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: criarInvestimento,
    onSuccess: () => invalidarDependentesDeLancamentos(queryClient),
  });
}

/** Informar quanto vale não mexe em dinheiro: contas e lançamentos ficam como estão. */
const invalidarValores = (queryClient: QueryClient) =>
  Promise.all([
    queryClient.invalidateQueries({ queryKey: CHAVES.investimentos }),
    queryClient.invalidateQueries({ queryKey: CHAVES.painel }),
  ]);

function useEscrita<TDados>(
  acao: (dados: TDados) => Promise<void>,
  recarregar: (queryClient: QueryClient) => Promise<unknown> = invalidarDependentesDeLancamentos,
) {
  const queryClient = useQueryClient();
  return useMutation({ mutationFn: acao, onSuccess: () => recarregar(queryClient) });
}

export function useResgatar(produtoId: string) {
  return useEscrita((dados: DadosResgatar) => resgatar(produtoId, dados));
}

export function useEditarInvestimento(produtoId: string) {
  return useEscrita((dados: DadosEditarInvestimento) => editarInvestimento(produtoId, dados));
}

/** `aoConcluir` roda antes de recarregar: com o produto ativo, o botão que chamou sai da tela. */
export function useDesarquivarInvestimento(produtoId: string, aoConcluir: () => void) {
  return useEscrita<void>(
    () => desarquivarInvestimento(produtoId),
    (queryClient) => {
      aoConcluir();
      return invalidarDependentesDeLancamentos(queryClient);
    },
  );
}

/** `aoConcluir` sai da tela antes de recarregar: um produto arquivado apareceria nela por um instante. */
export function useArquivarInvestimento(produtoId: string, aoConcluir: () => void) {
  return useEscrita<void>(
    () => arquivarInvestimento(produtoId),
    (queryClient) => {
      aoConcluir();
      return invalidarDependentesDeLancamentos(queryClient);
    },
  );
}

/** Tira o detalhe do cache antes de recarregar: buscar de novo um produto excluído daria 404. */
export function useExcluirInvestimento(produtoId: string, aoConcluir: () => void) {
  return useEscrita<void>(
    () => excluirInvestimento(produtoId),
    (queryClient) => {
      aoConcluir();
      queryClient.removeQueries({ queryKey: chaveDoDetalhe(produtoId) });
      return invalidarDependentesDeLancamentos(queryClient);
    },
  );
}

/** Com `valorId`, corrige aquele; sem ele, informa um novo. */
export function useSalvarValor(produtoId: string, valorId?: string) {
  return useEscrita(
    (dados: DadosValor) =>
      valorId ? editarValor(produtoId, valorId, dados) : informarValor(produtoId, dados),
    invalidarValores,
  );
}

/** Um valor informado, ou uma receita ou despesa antiga. Aplicação e resgate usam `useExcluirMovimentacao`. */
export function useExcluirRegistro(produtoId: string, item: ItemDoHistorico) {
  const ehValor = item.tipo === 'VALOR';
  return useEscrita<void>(
    () => (ehValor ? excluirValor(produtoId, item.id) : excluirLancamentoAntigo(item.id)),
    ehValor ? invalidarValores : invalidarDependentesDeLancamentos,
  );
}
