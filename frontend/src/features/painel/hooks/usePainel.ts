import { keepPreviousData, useQuery } from '@tanstack/react-query';
import {
  buscarGastosPorCategoria,
  buscarMeses,
  buscarSaldos,
  listarVencimentos,
} from '@/features/painel/api/painel';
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

/** O mesmo ano serve às barras do mês e às linhas do ano: trocar de mês dentro do ano não busca de novo. */
export function useMesesDoAno(ano: number) {
  return useQuery({ queryKey: [...CHAVES.painel, 'meses', ano], queryFn: () => buscarMeses(ano) });
}

export function useGastosPorCategoria(mes: Mes) {
  return useQuery({
    queryKey: [...CHAVES.painel, 'gastos-por-categoria', mes],
    queryFn: () => buscarGastosPorCategoria(mes),
  });
}
