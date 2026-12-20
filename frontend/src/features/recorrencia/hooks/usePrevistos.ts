import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ajustarDataPrevisto,
  confirmarPrevisto,
  desfazerPulo,
  listarPrevistos,
  pularPrevisto,
  type DadosConfirmar,
  type DadosConfirmarNoCartao,
  type Previsto,
} from '@/features/recorrencia/api/previstos';
import { CHAVES } from '@/lib/chavesConsulta';
import type { Mes } from '@/lib/mes';
import { invalidarDependentesDeLancamentos } from '@/lib/recarregarAposLancamento';

export function usePrevistos(mes: Mes) {
  return useQuery({ queryKey: CHAVES.previstos(mes), queryFn: () => listarPrevistos(mes) });
}

/** Pular, desfazer e ajustar só mudam os previstos: `recorrencias` cobre os de todos os meses. */
function useEscritaDoPrevisto<TDados>(acao: (dados: TDados) => Promise<void>) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: acao,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CHAVES.recorrencias }),
  });
}

export function usePularPrevisto() {
  return useEscritaDoPrevisto((previsto: Previsto) => pularPrevisto(previsto));
}

export function useDesfazerPulo() {
  return useEscritaDoPrevisto((previsto: Previsto) => desfazerPulo(previsto));
}

export function useAjustarData(previsto: Previsto) {
  return useEscritaDoPrevisto((data: string | null) => ajustarDataPrevisto(previsto, data));
}

/** Confirmar cria um lançamento: recarrega saldo, extrato, Lançamentos, categorias e os previstos. */
export function useConfirmarPrevisto(previsto: Previsto) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (dados: DadosConfirmar) => confirmarPrevisto(previsto, dados),
    onSuccess: () => invalidarDependentesDeLancamentos(queryClient),
  });
}

/** No cartão, cria uma compra: só as faturas e os previstos mudam. */
export function useConfirmarNoCartao(previsto: Previsto) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (dados: DadosConfirmarNoCartao) => confirmarPrevisto(previsto, dados),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: CHAVES.cartoes }),
        queryClient.invalidateQueries({ queryKey: CHAVES.recorrencias }),
      ]),
  });
}
