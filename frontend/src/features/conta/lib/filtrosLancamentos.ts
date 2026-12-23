import type { Categoria, TipoCategoria } from '@/api/categorias';
import type { LancamentoDoMes } from '@/features/conta/api/contas';
import { normalizarTexto } from '@/lib/texto';

/** Aplicar num produto é uma transferência; aqui ela vira um tipo à parte. */
export const TIPOS_FILTRO = ['RECEITA', 'DESPESA', 'TRANSFERENCIA', 'INVESTIMENTO'] as const;
export type TipoFiltro = (typeof TIPOS_FILTRO)[number];

/** Valor de `categoria` na URL para os lançamentos sem categoria. */
export const SEM_CATEGORIA = 'sem';

export type Filtros = {
  conta: string | null;
  tipo: TipoFiltro | null;
  /** Id da categoria ou {@link SEM_CATEGORIA}. */
  categoria: string | null;
  busca: string;
};

export const SEM_FILTROS: Filtros = { conta: null, tipo: null, categoria: null, busca: '' };

export type Opcao = { valor: string; rotulo: string };

/** Categoria que pode ser escolhida no filtro: uma ativa ou uma arquivada que aparece no mês. */
export type CategoriaDoFiltro = {
  id: string;
  nome: string;
  tipo: TipoCategoria;
  arquivada: boolean;
};

export function tipoDoFiltro(item: LancamentoDoMes): TipoFiltro {
  if (item.tipo === 'PAGAMENTO_FATURA') return 'DESPESA';
  return item.natureza === 'INVESTIMENTO' ? 'INVESTIMENTO' : item.tipo;
}

/**
 * Os filtros já vêm validados por {@link lerFiltros}. Na transferência, a conta vale pela origem ou pelo
 * destino. Com categoria escolhida, a transferência e o pagamento de fatura nunca aparecem: eles não têm categoria, nem
 * entram em "Sem categoria". Quem tem são as compras do cartão (ver filtrarCompras). A busca olha só a
 * descrição, sem acento nem maiúscula; sem descrição, o item não aparece numa busca.
 */
export function filtrarLancamentos(itens: LancamentoDoMes[], filtros: Filtros): LancamentoDoMes[] {
  const busca = normalizarTexto(filtros.busca);
  return itens.filter(
    (item) =>
      (!filtros.conta ||
        item.conta.id === filtros.conta ||
        item.contaDestino?.id === filtros.conta) &&
      (!filtros.tipo || tipoDoFiltro(item) === filtros.tipo) &&
      (!filtros.categoria || daCategoria(item, filtros.categoria)) &&
      (!busca || normalizarTexto(item.descricao ?? '').includes(busca)),
  );
}

function daCategoria(item: LancamentoDoMes, categoria: string) {
  if (item.tipo === 'TRANSFERENCIA' || item.tipo === 'PAGAMENTO_FATURA') return false;
  return categoria === SEM_CATEGORIA ? item.categoria === null : item.categoria?.id === categoria;
}

export function temFiltro(filtros: Filtros) {
  return Boolean(filtros.conta || filtros.tipo || filtros.categoria || filtros.busca.trim());
}

/** As contas ativas e, com "(arquivada)", as arquivadas que aparecem no mês. Os produtos não são contas. */
export function opcoesDeConta(
  ativas: { id: string; nome: string }[],
  itens: LancamentoDoMes[],
): Opcao[] {
  const ids = new Set(ativas.map((c) => c.id));
  const outras = new Map<string, string>();
  for (const item of itens) {
    // Receita ou despesa antiga de um produto, ou transferência antiga entre dois: nenhuma conta comum
    if (item.produtoId && !item.natureza) continue;
    for (const conta of [item.conta, item.contaDestino]) {
      if (!conta || ids.has(conta.id) || conta.id === item.produtoId) continue;
      // Sem ser arquivada, só falta enquanto a lista de contas não chega
      outras.set(conta.id, conta.arquivada ? `${conta.nome} (arquivada)` : conta.nome);
    }
  }
  return [
    ...ativas.map((c) => ({ valor: c.id, rotulo: c.nome })),
    ...[...outras]
      .sort(([, a], [, b]) => a.localeCompare(b, 'pt-BR'))
      .map(([valor, rotulo]) => ({ valor, rotulo })),
  ];
}

/**
 * As categorias ativas e as arquivadas que aparecem no mês, nos lançamentos ou nas compras do cartão, que são
 * sempre de despesa. O item do mês traz só o id e o nome da
 * categoria: o tipo dela é o tipo do lançamento, porque a categoria sempre tem o tipo do lançamento.
 */
export function categoriasDoFiltro(
  ativas: Categoria[],
  itens: LancamentoDoMes[],
  compras: { categoria: { id: string; nome: string } | null }[] = [],
): CategoriaDoFiltro[] {
  const ids = new Set(ativas.map((c) => c.id));
  const arquivadas = new Map<string, CategoriaDoFiltro>();
  for (const item of itens) {
    if (item.tipo !== 'RECEITA' && item.tipo !== 'DESPESA') continue;
    if (item.categoria && !ids.has(item.categoria.id)) {
      arquivadas.set(item.categoria.id, { ...item.categoria, tipo: item.tipo, arquivada: true });
    }
  }
  for (const { categoria } of compras) {
    if (categoria && !ids.has(categoria.id)) {
      arquivadas.set(categoria.id, { ...categoria, tipo: 'DESPESA', arquivada: true });
    }
  }
  return [
    ...ativas.map(({ id, nome, tipo }) => ({ id, nome, tipo, arquivada: false })),
    ...[...arquivadas.values()].sort((a, b) => a.nome.localeCompare(b.nome, 'pt-BR')),
  ];
}

const TIPO_NO_ROTULO: Record<TipoCategoria, string> = { RECEITA: 'receita', DESPESA: 'despesa' };

/**
 * "Sem categoria" e as categorias do tipo escolhido. Sem tipo, o rótulo diz o tipo, porque o mesmo nome
 * pode existir em receita e em despesa. Transferência e investimento não têm categoria: nenhuma opção.
 */
export function opcoesDeCategoria(
  categorias: CategoriaDoFiltro[],
  tipo: TipoFiltro | null,
): Opcao[] {
  if (tipo === 'TRANSFERENCIA' || tipo === 'INVESTIMENTO') return [];
  const doTipo = tipo ? categorias.filter((c) => c.tipo === tipo) : categorias;
  return [
    { valor: SEM_CATEGORIA, rotulo: 'Sem categoria' },
    ...doTipo.map((c) => {
      const detalhes = [tipo ? null : TIPO_NO_ROTULO[c.tipo], c.arquivada ? 'arquivada' : null];
      const sufixo = detalhes.filter(Boolean).join(', ');
      return { valor: c.id, rotulo: sufixo ? `${c.nome} (${sufixo})` : c.nome };
    }),
  ];
}

/**
 * Lê os filtros da URL. Valor inválido (tipo desconhecido, conta ou categoria que não está nas opções, ou
 * categoria de outro tipo) vale como "Todas": a URL pode ter sido editada à mão ou ser de um link antigo.
 */
export function lerFiltros(
  parametros: URLSearchParams,
  contas: Opcao[],
  categorias: CategoriaDoFiltro[],
): Filtros {
  const tipoNaUrl = parametros.get('tipo');
  const tipo = TIPOS_FILTRO.find((t) => t === tipoNaUrl) ?? null;
  return {
    conta: valida(parametros.get('conta'), contas),
    tipo,
    categoria: valida(parametros.get('categoria'), opcoesDeCategoria(categorias, tipo)),
    busca: parametros.get('busca') ?? '',
  };
}

function valida(valor: string | null, opcoes: Opcao[]) {
  return valor !== null && opcoes.some((o) => o.valor === valor) ? valor : null;
}

/** Troca um ou mais filtros. Se o tipo novo deixa a categoria escolhida sem sentido, ela volta a "Todas". */
export function mudarFiltros(
  atuais: Filtros,
  mudanca: Partial<Filtros>,
  categorias: CategoriaDoFiltro[],
): Filtros {
  const novos = { ...atuais, ...mudanca };
  const categoriaValida = opcoesDeCategoria(categorias, novos.tipo).some(
    (o) => o.valor === novos.categoria,
  );
  return categoriaValida ? novos : { ...novos, categoria: null };
}

/** Só os filtros ligados vão para a URL. */
export function parametrosDosFiltros(filtros: Filtros): URLSearchParams {
  const parametros = new URLSearchParams();
  if (filtros.conta) parametros.set('conta', filtros.conta);
  if (filtros.tipo) parametros.set('tipo', filtros.tipo);
  if (filtros.categoria) parametros.set('categoria', filtros.categoria);
  if (filtros.busca) parametros.set('busca', filtros.busca);
  return parametros;
}
