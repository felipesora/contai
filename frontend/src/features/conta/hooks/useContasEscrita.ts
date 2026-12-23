import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  buscarLancamentosDeHoje,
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
  listarContasArquivadas,
  listarExtrato,
  listarLancamentosDoMes,
  trocarCategoria,
  type DadosEditarConta,
  type DadosEditarLancamento,
  type DadosEditarTransferencia,
  type DadosNovaConta,
  type DadosNovaTransferencia,
  type DadosNovoLancamento,
} from '@/features/conta/api/contas';
import type { Conta } from '@/api/contas';
import { listarComprasPagas } from '@/features/conta/api/comprasPagas';
import { CHAVES } from '@/lib/chavesConsulta';
import type { ValorApi } from '@/lib/dinheiro';
import type { Mes } from '@/lib/mes';
import { invalidarDependentesDeLancamentos } from '@/lib/recarregarAposLancamento';

export function useContasArquivadas({ ativo = true } = {}) {
  return useQuery({
    queryKey: CHAVES.contasArquivadas,
    queryFn: listarContasArquivadas,
    enabled: ativo,
  });
}

export function useExtrato(contaId: string, mes: Mes, { ativo = true } = {}) {
  return useQuery({
    queryKey: [...CHAVES.extrato, contaId, mes],
    queryFn: () => listarExtrato(contaId, mes),
    enabled: ativo,
  });
}

/** Começa com a chave das contas: toda escrita de lançamento já a recarrega. */
export function useLancamentosDeHoje(contaId: string) {
  return useQuery({
    queryKey: [...CHAVES.contas, contaId, 'lancamentosDeHoje'],
    queryFn: () => buscarLancamentosDeHoje(contaId),
  });
}

export function useLancamentosDoMes(mes: Mes) {
  return useQuery({
    queryKey: [...CHAVES.lancamentosDoMes, mes],
    queryFn: () => listarLancamentosDoMes(mes),
  });
}

/** As compras do cartão que contam no mês. Começa com `cartoes`: muda junto com as faturas. */
export function useComprasPagas(mes: Mes) {
  return useQuery({ queryKey: CHAVES.comprasPagas(mes), queryFn: () => listarComprasPagas(mes) });
}

/**
 * Toda escrita pode mudar o saldo das contas e o extrato: o saldo inicial é recalculado no backend
 * (ADR 0022), e uma transferência mexe em duas contas. Por isso recarrega tudo que depende de lançamentos.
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
      return invalidarDependentesDeLancamentos(queryClient);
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
      queryClient.setQueryData<Conta[]>(CHAVES.contas, (ativas) =>
        ativas ? [...ativas, { ...conta, arquivada: false }] : ativas,
      );
      // Os lançamentos do mês, as recorrências e os cartões dizem se a conta está arquivada: as linhas dela mudam
      return Promise.all([
        queryClient.invalidateQueries({ queryKey: CHAVES.contas }),
        queryClient.invalidateQueries({ queryKey: CHAVES.lancamentosDoMes }),
        queryClient.invalidateQueries({ queryKey: CHAVES.recorrencias }),
        queryClient.invalidateQueries({ queryKey: CHAVES.cartoes }),
        queryClient.invalidateQueries({ queryKey: CHAVES.investimentos }),
        queryClient.invalidateQueries({ queryKey: CHAVES.painel }),
      ]);
    },
  });
}

export function useEditarLancamento(lancamentoId: string) {
  return useEscrita((dados: DadosEditarLancamento) => editarLancamento(lancamentoId, dados));
}

/** Na lista de Lançamentos: cada linha tem a sua, para só ela ficar desativada enquanto salva. */
export function useTrocarCategoria(lancamentoId: string) {
  return useEscrita((categoriaId: string | null) => trocarCategoria(lancamentoId, categoriaId));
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
