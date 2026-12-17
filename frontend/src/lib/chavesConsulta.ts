import type { Mes } from '@/lib/mes';

/**
 * Chaves do TanStack Query usadas por mais de uma funcionalidade. Invalidar uma chave invalida também as
 * que começam com ela: invalidar `categorias` atualiza a lista de ativas, a de arquivadas e os totais.
 */
export const CHAVES = {
  contas: ['contas'],
  contasArquivadas: ['contas', 'arquivadas'],
  extrato: ['extrato'],
  categorias: ['categorias'],
  categoriasArquivadas: ['categorias', 'arquivadas'],
  totaisDasCategorias: ['categorias', 'totais'],
  totaisDoMes: (mes: Mes) => ['categorias', 'totais', mes],
} as const;
