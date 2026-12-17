import type { Categoria, TipoCategoria, TotalDoMes } from '@/api/categorias';
import { somar, type ValorApi } from '@/lib/dinheiro';

/** `categoria: null` é a linha "Sem categoria", que não é uma categoria de verdade e não tem ações. */
export type LinhaDoGrupo = {
  categoria: { id: string; nome: string; arquivada: boolean } | null;
  total: ValorApi;
};

export type Grupo = {
  tipo: TipoCategoria;
  titulo: string;
  total: ValorApi;
  linhas: LinhaDoGrupo[];
};

const TITULOS: Record<TipoCategoria, string> = { DESPESA: 'Despesas', RECEITA: 'Receitas' };

const porNome = (a: LinhaDoGrupo, b: LinhaDoGrupo) =>
  a.categoria!.nome.localeCompare(b.categoria!.nome, 'pt-BR', { sensitivity: 'base' });

/**
 * Junta as categorias ativas com os totais do mês, em dois grupos (despesas, depois receitas):
 * - categoria ativa sem lançamento no mês aparece com zero;
 * - arquivada só aparece se teve lançamento no mês (ela vem só nos totais);
 * - "Sem categoria" fica por último em cada grupo, com zero se não houver lançamento.
 */
export function montarGrupos(ativas: Categoria[], totais: TotalDoMes[]): Grupo[] {
  return (['DESPESA', 'RECEITA'] as const).map((tipo) => {
    const totaisDoTipo = totais.filter((t) => t.tipo === tipo);
    const totalDe = (id: string) => totaisDoTipo.find((t) => t.categoria?.id === id)?.total;

    const comCategoria: LinhaDoGrupo[] = [
      ...ativas
        .filter((c) => c.tipo === tipo)
        .map((c) => ({
          categoria: { id: c.id, nome: c.nome, arquivada: false },
          total: totalDe(c.id) ?? '0.00',
        })),
      ...totaisDoTipo
        .filter((t) => t.categoria?.arquivada)
        .map((t) => ({ categoria: t.categoria, total: t.total })),
    ].sort(porNome);

    const semCategoria: LinhaDoGrupo = {
      categoria: null,
      total: totaisDoTipo.find((t) => t.categoria === null)?.total ?? '0.00',
    };
    const linhas = [...comCategoria, semCategoria];

    return { tipo, titulo: TITULOS[tipo], total: somar(linhas.map((l) => l.total)), linhas };
  });
}
