import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  corrigirSaldoDeHoje,
  criarConta,
  criarLancamento,
  criarTransferencia,
  listarContas,
  listarExtrato,
  type DadosNovaConta,
  type DadosNovaTransferencia,
  type DadosNovoLancamento,
} from '@/features/conta/api/contas';
import type { ValorApi } from '@/lib/dinheiro';
import type { Mes } from '@/lib/mes';

const CHAVE_CONTAS = ['contas'] as const;
const CHAVE_EXTRATO = ['extrato'] as const;

export function useContas() {
  return useQuery({ queryKey: CHAVE_CONTAS, queryFn: listarContas });
}

export function useExtrato(contaId: string, mes: Mes) {
  return useQuery({
    queryKey: [...CHAVE_EXTRATO, contaId, mes],
    queryFn: () => listarExtrato(contaId, mes),
  });
}

/**
 * Toda escrita pode mudar o saldo das contas e o extrato: o saldo inicial é recalculado no backend
 * (ADR 0022), e uma transferência mexe em duas contas. Por isso invalida as duas listas.
 */
function useEscrita<TDados, TResultado>(acao: (dados: TDados) => Promise<TResultado>) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: acao,
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: CHAVE_CONTAS }),
        queryClient.invalidateQueries({ queryKey: CHAVE_EXTRATO }),
      ]),
  });
}

export function useCriarConta() {
  return useEscrita((dados: DadosNovaConta) => criarConta(dados));
}

export function useCorrigirSaldo(contaId: string) {
  return useEscrita((saldoDeHoje: ValorApi) => corrigirSaldoDeHoje(contaId, saldoDeHoje));
}

export function useCriarLancamento() {
  return useEscrita((dados: DadosNovoLancamento) => criarLancamento(dados));
}

export function useCriarTransferencia() {
  return useEscrita((dados: DadosNovaTransferencia) => criarTransferencia(dados));
}
