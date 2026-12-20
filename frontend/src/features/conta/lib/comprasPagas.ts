import type { CompraPaga } from '@/features/conta/api/comprasPagas';
import type { LancamentoDoMes } from '@/features/conta/api/contas';
import { SEM_CATEGORIA, type Filtros } from '@/features/conta/lib/filtrosLancamentos';
import { formatarData } from '@/lib/formatadores';
import { nomeDoMesDe } from '@/lib/mes';
import { normalizarTexto } from '@/lib/texto';

/**
 * As compras do cartão só aparecem com uma categoria escolhida. Sem ela, quem aparece é o pagamento da fatura, e
 * mostrar os dois contaria o gasto duas vezes. A conta é a que pagou a fatura, e o tipo é sempre despesa: o estorno
 * diminui o gasto, e não é uma receita.
 */
export function filtrarCompras(compras: CompraPaga[], filtros: Filtros): CompraPaga[] {
  const { categoria, conta, tipo } = filtros;
  if (!categoria || (tipo && tipo !== 'DESPESA')) return [];
  const busca = normalizarTexto(filtros.busca);
  return compras.filter(
    (compra) =>
      (categoria === SEM_CATEGORIA
        ? compra.categoria === null
        : compra.categoria?.id === categoria) &&
      (!conta || compra.conta.id === conta) &&
      (!busca || normalizarTexto(compra.descricao ?? '').includes(busca)),
  );
}

export function tituloDaCompra({ tipo, descricao }: Pick<CompraPaga, 'tipo' | 'descricao'>) {
  return descricao ?? (tipo === 'ESTORNO' ? 'Estorno' : 'Compra');
}

/** "15/11/2026 · Nubank, fatura de dezembro · 2 de 3". */
export function detalhesDaCompra(compra: CompraPaga): string {
  return [
    formatarData(compra.data),
    `${compra.cartao.nome}, fatura de ${nomeDoMesDe(compra.mesFatura)}`,
    compra.tipo === 'ESTORNO' && 'Estorno',
    compra.parcelas > 1 && `${compra.parcela}\u00a0de\u00a0${compra.parcelas}`,
  ]
    .filter(Boolean)
    .join(' · ');
}

export type LinhaDaLista =
  { tipo: 'lancamento'; item: LancamentoDoMes } | { tipo: 'compra'; compra: CompraPaga };

/** Do mais novo para o mais antigo; no mesmo dia, os lançamentos antes, na ordem da API. */
export function juntarPorData(itens: LancamentoDoMes[], compras: CompraPaga[]): LinhaDaLista[] {
  const data = (linha: LinhaDaLista) =>
    linha.tipo === 'compra' ? linha.compra.data : linha.item.data;
  const linhas: LinhaDaLista[] = [
    ...itens.map((item) => ({ tipo: 'lancamento' as const, item })),
    ...compras.map((compra) => ({ tipo: 'compra' as const, compra })),
  ];
  return linhas.sort((a, b) => data(b).localeCompare(data(a)));
}
