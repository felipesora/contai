import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  criarRecorrencia,
  editarRecorrencia,
  encerrarRecorrencia,
  excluirRecorrencia,
  listarRecorrencias,
  listarRecorrenciasEncerradas,
  type DadosEditarRecorrencia,
  type DadosNovaRecorrencia,
} from '@/features/recorrencia/api/recorrencias';
import { CHAVES } from '@/lib/chavesConsulta';
import type { Mes } from '@/lib/mes';

export function useRecorrencias() {
  return useQuery({ queryKey: CHAVES.recorrencias, queryFn: listarRecorrencias });
}

export function useRecorrenciasEncerradas() {
  return useQuery({
    queryKey: CHAVES.recorrenciasEncerradas,
    queryFn: listarRecorrenciasEncerradas,
  });
}

/** Toda escrita invalida `recorrencias`: as ativas, as encerradas e os previstos começam com ela. */
function useEscrita<TDados, TResultado>(acao: (dados: TDados) => Promise<TResultado>) {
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

export function useCriarRecorrencia() {
  return useEscrita((dados: DadosNovaRecorrencia) => criarRecorrencia(dados));
}

export function useEditarRecorrencia(recorrenciaId: string) {
  return useEscrita((dados: DadosEditarRecorrencia) => editarRecorrencia(recorrenciaId, dados));
}

export function useEncerrarRecorrencia() {
  return useEscrita(({ id, ultimoMes }: { id: string; ultimoMes: Mes }) =>
    encerrarRecorrencia(id, ultimoMes),
  );
}

export function useExcluirRecorrencia() {
  return useEscrita((recorrenciaId: string) => excluirRecorrencia(recorrenciaId));
}
