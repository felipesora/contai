import type { QueryClient } from '@tanstack/react-query';
import { CHAVES } from '@/lib/chavesConsulta';

/**
 * Recarrega tudo que depende de lançamentos: o saldo das contas, o extrato, os lançamentos do mês e as
 * categorias, cujos totais do mês somam os lançamentos. Toda escrita de lançamento chama, venha ela de
 * uma conta ou de uma recorrência.
 */
export function invalidarDependentesDeLancamentos(queryClient: QueryClient) {
  return Promise.all([
    queryClient.invalidateQueries({ queryKey: CHAVES.contas }),
    queryClient.invalidateQueries({ queryKey: CHAVES.extrato }),
    queryClient.invalidateQueries({ queryKey: CHAVES.lancamentosDoMes }),
    queryClient.invalidateQueries({ queryKey: CHAVES.categorias }),
  ]);
}
