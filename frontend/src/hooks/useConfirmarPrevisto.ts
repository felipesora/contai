import { useMutation, useQueryClient } from '@tanstack/react-query';
import {
  confirmarPrevisto,
  type AlvoDoPrevisto,
  type DadosConfirmar,
  type DadosConfirmarNoCartao,
} from '@/api/previstos';
import { CHAVES } from '@/lib/chavesConsulta';
import { invalidarDependentesDeLancamentos } from '@/lib/recarregarAposLancamento';

/** Confirmar cria um lançamento: recarrega saldo, extrato, Lançamentos, categorias e os previstos. */
export function useConfirmarPrevisto(previsto: AlvoDoPrevisto) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (dados: DadosConfirmar) => confirmarPrevisto(previsto, dados),
    onSuccess: () => invalidarDependentesDeLancamentos(queryClient),
  });
}

/** No cartão, cria uma compra: só as faturas e os previstos mudam. */
export function useConfirmarNoCartao(previsto: AlvoDoPrevisto) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (dados: DadosConfirmarNoCartao) => confirmarPrevisto(previsto, dados),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: CHAVES.cartoes }),
        queryClient.invalidateQueries({ queryKey: CHAVES.recorrencias }),
        queryClient.invalidateQueries({ queryKey: CHAVES.painel }),
      ]),
  });
}
