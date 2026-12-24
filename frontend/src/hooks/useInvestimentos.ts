import { useQuery } from '@tanstack/react-query';
import { listarInvestimentos } from '@/api/investimentos';
import { CHAVES } from '@/lib/chavesConsulta';

/** Os produtos ativos e o total deles. */
export function useInvestimentos({ ativo = true } = {}) {
  return useQuery({
    queryKey: CHAVES.investimentos,
    queryFn: () => listarInvestimentos({ arquivados: false }),
    enabled: ativo,
  });
}
