import type { Mes } from '@/lib/mes';

/**
 * Chaves do TanStack Query usadas por mais de uma funcionalidade. Invalidar uma chave invalida também as
 * que começam com ela: invalidar `categorias` atualiza a lista de ativas, a de arquivadas e os totais.
 */
export const CHAVES = {
  contas: ['contas'],
  contasArquivadas: ['contas', 'arquivadas'],
  extrato: ['extrato'],
  /** Lançamentos do mês de todas as contas; a consulta acrescenta o mês. */
  lancamentosDoMes: ['lancamentosDoMes'],
  categorias: ['categorias'],
  categoriasArquivadas: ['categorias', 'arquivadas'],
  totaisDoMes: (mes: Mes) => ['categorias', 'totais', mes],
  /** Os previstos do mês devem começar com esta chave, para mudar junto quando uma recorrência muda. */
  recorrencias: ['recorrencias'],
  recorrenciasEncerradas: ['recorrencias', 'encerradas'],
  previstos: (mes: Mes) => ['recorrencias', 'previstos', mes],
  /** Cada cartão traz os totais das faturas dele. As consultas de fatura começam com esta chave. */
  cartoes: ['cartoes'],
  cartoesArquivados: ['cartoes', 'arquivados'],
  /** As compras que contam no mês, pelo pagamento da fatura. */
  comprasPagas: (mes: Mes) => ['cartoes', 'compras-pagas', mes],
  /** O detalhe de um produto começa com esta chave. */
  investimentos: ['investimentos'],
  investimentosArquivados: ['investimentos', 'arquivados'],
  /**
   * Tudo da tela inicial. Ela soma contas, lançamentos, recorrências e faturas, e mostra os nomes de contas, cartões e
   * categorias: toda escrita desses módulos invalida esta chave.
   */
  painel: ['painel'],
} as const;
