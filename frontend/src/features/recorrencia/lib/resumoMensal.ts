import type { Recorrencia } from '@/features/recorrencia/api/recorrencias';
import { deCentavos, paraCentavos, type ValorApi } from '@/lib/dinheiro';
import type { Mes } from '@/lib/mes';

export type CategoriaDoResumo = {
  /** Null é "Sem categoria". */
  id: string | null;
  /** O nome como vem da API, para o ícone. Null no "Sem categoria". */
  categoria: string | null;
  /** Positivo: quanto se gasta por mês. */
  porMes: ValorApi;
  quantidade: number;
  /** De 0 a 100, em relação à maior categoria: só para desenhar a barra. */
  larguraDaBarra: number;
};

export type ResumoMensal = { total: ValorApi; categorias: CategoriaDoResumo[] };

/**
 * Quanto as despesas que se repetem custam por mês, na foto de hoje: entra o que já começou e não
 * acabou, com o fim inclusive. A anual conta 1/12. Null sem nenhuma despesa.
 *
 * A conta é feita por ano e dividida uma vez só por categoria, e o total soma as categorias já arredondadas: assim ele
 * bate com as linhas na tela.
 */
export function resumoMensal(recorrencias: Recorrencia[], mesAtual: Mes): ResumoMensal | null {
  const grupos = new Map<
    string | null,
    { categoria: string | null; porAno: bigint; quantidade: number }
  >();
  for (const { tipo, valor, frequencia, categoria, inicio, fim } of recorrencias) {
    if (tipo !== 'DESPESA' || inicio > mesAtual || (fim !== null && fim < mesAtual)) continue;
    const id = categoria?.id ?? null;
    const grupo = grupos.get(id) ?? {
      categoria: categoria?.nome ?? null,
      porAno: 0n,
      quantidade: 0,
    };
    // A despesa vem negativa da API
    grupo.porAno -= paraCentavos(valor) * (frequencia === 'MENSAL' ? 12n : 1n);
    grupo.quantidade += 1;
    grupos.set(id, grupo);
  }
  if (grupos.size === 0) return null;

  const categorias = [...grupos].map(([id, { categoria, porAno, quantidade }]) => ({
    id,
    categoria,
    quantidade,
    centavos: dividirPor12(porAno),
  }));
  categorias.sort((a, b) => {
    if (a.id === null || b.id === null) return a.id === null ? 1 : -1;
    if (a.centavos !== b.centavos) return a.centavos > b.centavos ? -1 : 1;
    return a.categoria!.localeCompare(b.categoria!, 'pt-BR');
  });

  const maior = categorias.reduce((max, { centavos }) => (centavos > max ? centavos : max), 0n);
  return {
    total: deCentavos(categorias.reduce((soma, { centavos }) => soma + centavos, 0n)),
    categorias: categorias.map(({ centavos, ...resto }) => ({
      ...resto,
      porMes: deCentavos(centavos),
      // Uma anual de poucos centavos pode dar zero por mês, e a maior também seria zero
      larguraDaBarra: maior === 0n ? 0 : Number((centavos * 1000n) / maior) / 10,
    })),
  };
}

/** Para o centavo mais próximo: a divisão de bigint corta as casas. Só para valor positivo. */
function dividirPor12(porAno: bigint): bigint {
  return (porAno + 6n) / 12n;
}
