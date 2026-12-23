import { useMutation, useQueryClient } from '@tanstack/react-query';
import {
  aplicar,
  editarMovimentacao,
  excluirMovimentacao,
  type DadosEditarMovimentacao,
  type DadosMovimentacao,
} from '@/api/movimentacoes';
import { invalidarDependentesDeLancamentos } from '@/lib/recarregarAposLancamento';

/** Aplicação e resgate são transferências: mudam também a conta, o extrato e os lançamentos. */
function useEscrita<TDados>(acao: (dados: TDados) => Promise<void>) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: acao,
    onSuccess: () => invalidarDependentesDeLancamentos(queryClient),
  });
}

/** O produto vai junto dos dados: no Novo lançamento, ele só é escolhido no formulário. */
export function useAplicar() {
  return useEscrita(({ produtoId, ...dados }: DadosMovimentacao & { produtoId: string }) =>
    aplicar(produtoId, dados),
  );
}

export function useEditarMovimentacao(produtoId: string, transferenciaId: string) {
  return useEscrita((dados: DadosEditarMovimentacao) =>
    editarMovimentacao(produtoId, transferenciaId, dados),
  );
}

export function useExcluirMovimentacao(produtoId: string, transferenciaId: string) {
  return useEscrita<void>(() => excluirMovimentacao(produtoId, transferenciaId));
}
