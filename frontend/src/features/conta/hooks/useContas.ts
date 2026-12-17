import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  arquivarConta,
  corrigirSaldoDeHoje,
  criarConta,
  criarLancamento,
  criarTransferencia,
  desarquivarConta,
  editarConta,
  editarLancamento,
  editarTransferencia,
  excluirConta,
  excluirLancamento,
  excluirTransferencia,
  listarContas,
  listarContasArquivadas,
  listarExtrato,
  type Conta,
  type DadosEditarConta,
  type DadosEditarLancamento,
  type DadosEditarTransferencia,
  type DadosNovaConta,
  type DadosNovaTransferencia,
  type DadosNovoLancamento,
} from '@/features/conta/api/contas';
import type { ValorApi } from '@/lib/dinheiro';
import type { Mes } from '@/lib/mes';

const CHAVE_CONTAS = ['contas'] as const;
// Começa com 'contas': toda escrita que invalida a lista de ativas invalida esta também.
const CHAVE_CONTAS_ARQUIVADAS = [...CHAVE_CONTAS, 'arquivadas'] as const;
const CHAVE_EXTRATO = ['extrato'] as const;

export function useContas() {
  return useQuery({ queryKey: CHAVE_CONTAS, queryFn: listarContas });
}

export function useContasArquivadas({ ativo = true } = {}) {
  return useQuery({
    queryKey: CHAVE_CONTAS_ARQUIVADAS,
    queryFn: listarContasArquivadas,
    enabled: ativo,
  });
}

export function useExtrato(contaId: string, mes: Mes, { ativo = true } = {}) {
  return useQuery({
    queryKey: [...CHAVE_EXTRATO, contaId, mes],
    queryFn: () => listarExtrato(contaId, mes),
    enabled: ativo,
  });
}

/**
 * Toda escrita pode mudar o saldo das contas e o extrato: o saldo inicial é recalculado no backend
 * (ADR 0022), e uma transferência mexe em duas contas. Por isso invalida as duas listas.
 *
 * `antesDeAtualizar` roda antes de recarregar as listas. Serve para sair da tela de uma conta que deixou
 * de existir: o onSuccess de quem chama só roda depois da recarga, e a tela mostraria "Conta não
 * encontrada" antes de navegar.
 */
function useEscrita<TDados, TResultado>(
  acao: (dados: TDados) => Promise<TResultado>,
  antesDeAtualizar?: () => void,
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: acao,
    onSuccess: () => {
      antesDeAtualizar?.();
      return Promise.all([
        queryClient.invalidateQueries({ queryKey: CHAVE_CONTAS }),
        queryClient.invalidateQueries({ queryKey: CHAVE_EXTRATO }),
      ]);
    },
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

export function useEditarConta(contaId: string) {
  return useEscrita((dados: DadosEditarConta) => editarConta(contaId, dados));
}

/** `aoConcluir` sai da tela antes de a lista de contas recarregar sem esta conta. */
export function useExcluirConta(contaId: string, aoConcluir: () => void) {
  return useEscrita(() => excluirConta(contaId), aoConcluir);
}

/** `aoConcluir` sai da tela antes de a lista de contas recarregar sem esta conta. */
export function useArquivarConta(contaId: string, aoConcluir: () => void) {
  return useEscrita(() => arquivarConta(contaId), aoConcluir);
}

/**
 * Põe a conta na lista de ativas antes de recarregar as duas listas: sem isso, entre uma recarga e a
 * outra a conta não estaria em nenhuma, e a tela mostraria "Conta não encontrada".
 *
 * `aoConcluir` roda antes disso: com a conta ativa, o botão de desarquivar some da tela, e o onSuccess
 * de quem chamou `mutate` não rodaria mais.
 */
export function useDesarquivarConta(conta: Conta, aoConcluir: () => void) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: () => desarquivarConta(conta.id),
    onSuccess: () => {
      aoConcluir();
      queryClient.setQueryData<Conta[]>(CHAVE_CONTAS, (ativas) =>
        ativas ? [...ativas, { ...conta, arquivada: false }] : ativas,
      );
      return queryClient.invalidateQueries({ queryKey: CHAVE_CONTAS });
    },
  });
}

export function useEditarLancamento(lancamentoId: string) {
  return useEscrita((dados: DadosEditarLancamento) => editarLancamento(lancamentoId, dados));
}

export function useExcluirLancamento() {
  return useEscrita((lancamentoId: string) => excluirLancamento(lancamentoId));
}

export function useEditarTransferencia(transferenciaId: string) {
  return useEscrita((dados: DadosEditarTransferencia) =>
    editarTransferencia(transferenciaId, dados),
  );
}

export function useExcluirTransferencia() {
  return useEscrita((transferenciaId: string) => excluirTransferencia(transferenciaId));
}
