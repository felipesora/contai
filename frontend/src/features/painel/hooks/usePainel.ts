import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { buscarSaldos, listarVencimentos } from '@/features/painel/api/painel';
import { CHAVES } from '@/lib/chavesConsulta';
import type { Mes } from '@/lib/mes';

/**
 * Ao trocar de mês, os cards de hoje continuam com o valor anterior enquanto o novo chega: ele não muda com o mês.
 * Só o saldo previsto espera, porque o anterior é de outro mês.
 */
export function useSaldos(mes: Mes) {
  return useQuery({
    queryKey: [...CHAVES.painel, 'saldos', mes],
    queryFn: () => buscarSaldos(mes),
    placeholderData: keepPreviousData,
  });
}

/** Sem o mês na chave: são sempre os de hoje, e trocar o mês do topo não busca de novo. */
export function useVencimentos() {
  return useQuery({ queryKey: [...CHAVES.painel, 'vencimentos'], queryFn: listarVencimentos });
}
