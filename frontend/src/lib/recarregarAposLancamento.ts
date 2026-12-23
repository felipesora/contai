import type { QueryClient } from '@tanstack/react-query';
import { CHAVES } from '@/lib/chavesConsulta';

/**
 * Recarrega tudo que depende de lançamentos: o saldo das contas, o extrato, os lançamentos do mês, as
 * categorias, cujos totais do mês somam os lançamentos, e as recorrências: o previsto confirmado mostra os
 * dados do lançamento, e excluir o lançamento faz o previsto voltar (ADR 0026). Os cartões também: mostram a
 * conta que paga, e excluir o pagamento reabre a fatura (ADR 0027). Os investimentos, porque aplicar e resgatar são
 * transferências (ADR 0030). E o painel, que soma tudo isso. Toda escrita de lançamento chama, venha ela de uma conta ou de uma recorrência.
 */
export function invalidarDependentesDeLancamentos(queryClient: QueryClient) {
  return Promise.all([
    queryClient.invalidateQueries({ queryKey: CHAVES.contas }),
    queryClient.invalidateQueries({ queryKey: CHAVES.extrato }),
    queryClient.invalidateQueries({ queryKey: CHAVES.lancamentosDoMes }),
    queryClient.invalidateQueries({ queryKey: CHAVES.categorias }),
    queryClient.invalidateQueries({ queryKey: CHAVES.recorrencias }),
    queryClient.invalidateQueries({ queryKey: CHAVES.cartoes }),
    queryClient.invalidateQueries({ queryKey: CHAVES.investimentos }),
    queryClient.invalidateQueries({ queryKey: CHAVES.painel }),
  ]);
}
