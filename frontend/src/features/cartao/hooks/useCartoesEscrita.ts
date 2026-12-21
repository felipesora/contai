import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  arquivarCartao,
  criarCartao,
  desarquivarCartao,
  editarCartao,
  excluirCartao,
  listarCartoesArquivados,
  type DadosEditarCartao,
  type DadosNovoCartao,
} from '@/features/cartao/api/cartoes';
import { CHAVES } from '@/lib/chavesConsulta';

export function useCartoesArquivados({ ativo = true } = {}) {
  return useQuery({
    queryKey: CHAVES.cartoesArquivados,
    queryFn: listarCartoesArquivados,
    enabled: ativo,
  });
}

/** As recorrências mostram o nome do cartão e se ele está arquivado, e por isso recarregam junto. */
function useEscrita<TDados, TResultado>(acao: (dados: TDados) => Promise<TResultado>) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: acao,
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: CHAVES.cartoes }),
        queryClient.invalidateQueries({ queryKey: CHAVES.recorrencias }),
        queryClient.invalidateQueries({ queryKey: CHAVES.painel }),
      ]),
  });
}

export function useCriarCartao() {
  return useEscrita((dados: DadosNovoCartao) => criarCartao(dados));
}

export function useEditarCartao(cartaoId: string) {
  return useEscrita((dados: DadosEditarCartao) => editarCartao(cartaoId, dados));
}

export function useArquivarCartao() {
  return useEscrita((cartaoId: string) => arquivarCartao(cartaoId));
}

export function useDesarquivarCartao() {
  return useEscrita((cartaoId: string) => desarquivarCartao(cartaoId));
}

export function useExcluirCartao() {
  return useEscrita((cartaoId: string) => excluirCartao(cartaoId));
}
