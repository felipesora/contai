import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  criarInvestimento,
  detalharInvestimento,
  listarInvestimentos,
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

export function useInvestimento(produtoId: string) {
  return useQuery({
    queryKey: [...CHAVES.investimentos, 'detalhe', produtoId],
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
