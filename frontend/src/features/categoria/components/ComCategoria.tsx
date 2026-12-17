import type { ReactNode } from 'react';
import type { Categoria } from '@/api/categorias';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import { useCategorias } from '@/hooks/useCategorias';
import { mensagemErro } from '@/lib/errosApi';

/**
 * Busca a categoria da URL na lista de ativas (a API não tem GET de uma categoria só) e trata os estados
 * de carregando, erro e categoria inexistente antes de mostrar a tela.
 */
export function ComCategoria({
  categoriaId,
  children,
}: {
  categoriaId: string;
  children: (categoria: Categoria) => ReactNode;
}) {
  const categorias = useCategorias();

  if (categorias.isPending) return <Carregando texto="Carregando categoria…" />;
  if (categorias.isError) {
    return (
      <ErroAoCarregar
        mensagem={`Não foi possível carregar a categoria: ${mensagemErro(categorias.error)}`}
        aoTentarDeNovo={() => categorias.refetch()}
      />
    );
  }

  const categoria = categorias.data.find((c) => c.id === categoriaId);
  if (categoria) return children(categoria);

  return (
    <Vazio>
      <p>Categoria não encontrada. Ela pode ter sido arquivada.</p>
      <LinkTexto to="/categorias" className="mt-2 inline-block">
        Ver minhas categorias
      </LinkTexto>
    </Vazio>
  );
}
