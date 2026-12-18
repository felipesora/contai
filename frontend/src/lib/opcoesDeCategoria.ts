import type { Categoria } from '@/api/categorias';

/**
 * Opções de categoria de uma receita ou despesa, no formulário e na lista de Lançamentos: "Sem categoria"
 * (valor `''`) e as ativas do tipo. Na edição, a categoria atual entra mesmo fora das ativas: ela
 * precisa estar nas opções desde o início, para o select abrir com ela escolhida antes de a lista
 * chegar ou se a lista falhar. Com a lista carregada, estar fora das ativas quer dizer arquivada.
 */
export function opcoesDeCategoriaDoLancamento(
  tipo: 'RECEITA' | 'DESPESA',
  ativas: Categoria[] | undefined,
  atual: { id: string; nome: string } | null,
) {
  const doTipo = (ativas ?? [])
    .filter((c) => c.tipo === tipo)
    .map((c) => ({ valor: c.id, rotulo: c.nome }));
  const atualFora = atual && !doTipo.some((o) => o.valor === atual.id);
  const opcaoAtual = atualFora
    ? [{ valor: atual.id, rotulo: ativas ? `${atual.nome} (arquivada)` : atual.nome }]
    : [];
  return [{ valor: '', rotulo: 'Sem categoria' }, ...opcaoAtual, ...doTipo];
}
