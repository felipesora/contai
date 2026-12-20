import type { ReactNode } from 'react';
import type { Cartao } from '@/api/cartoes';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import { useCartoes } from '@/hooks/useCartoes';
import { mensagemErro } from '@/lib/errosApi';

type Props = { cartaoId: string; children: (cartao: Cartao) => ReactNode };

/** Busca o cartão da URL na lista dos ativos: a API não tem GET de um só, e o arquivado não recebe compras. */
export function ComCartao({ cartaoId, children }: Props) {
  const cartoes = useCartoes();

  if (cartoes.isPending) return <Carregando texto="Carregando cartão…" />;
  if (cartoes.isError) {
    return (
      <ErroAoCarregar
        mensagem={`Não foi possível carregar o cartão: ${mensagemErro(cartoes.error)}`}
        aoTentarDeNovo={() => cartoes.refetch()}
      />
    );
  }
  const cartao = cartoes.data.find((c) => c.id === cartaoId);
  if (cartao) return children(cartao);

  return (
    <Vazio>
      <p>Cartão não encontrado. Ele pode ter sido arquivado ou excluído.</p>
      <LinkTexto to="/cartoes" className="mt-2 inline-block">
        Ver meus cartões
      </LinkTexto>
    </Vazio>
  );
}
