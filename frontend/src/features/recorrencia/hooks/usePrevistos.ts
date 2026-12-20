import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ajustarDataPrevisto,
  desfazerPulo,
  listarPrevistos,
  pularPrevisto,
  type Previsto,
} from '@/features/recorrencia/api/previstos';
import { CHAVES } from '@/lib/chavesConsulta';
import type { Mes } from '@/lib/mes';

export function usePrevistos(mes: Mes) {
  return useQuery({ queryKey: CHAVES.previstos(mes), queryFn: () => listarPrevistos(mes) });
}

/** Pular, desfazer e ajustar só mudam os previstos, de todos os meses em `recorrencias`, e o painel. */
function useEscritaDoPrevisto<TDados>(acao: (dados: TDados) => Promise<void>) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: acao,
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: CHAVES.recorrencias }),
        queryClient.invalidateQueries({ queryKey: CHAVES.painel }),
      ]),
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
