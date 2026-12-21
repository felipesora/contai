import type { ReactNode } from 'react';
import type { Cartao } from '@/api/cartoes';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import { useCartoesArquivados } from '@/features/cartao/hooks/useCartoesEscrita';
import { useCartoes } from '@/hooks/useCartoes';
import { mensagemErro } from '@/lib/errosApi';

type Props = {
  cartaoId: string;
  /** Procura também nos arquivados. Só a fatura usa: as outras telas mudam o cartão, e arquivado não muda. */
  incluirArquivados?: boolean;
  children: (cartao: Cartao) => ReactNode;
};

/** Busca o cartão da URL na lista de cartões: a API não tem GET de um só. */
export function ComCartao({ cartaoId, incluirArquivados = false, children }: Props) {
  const ativos = useCartoes();
  const ativo = ativos.data?.find((c) => c.id === cartaoId);
  // Os arquivados só são buscados quando o cartão não está entre os ativos
  const procurarNosArquivados = incluirArquivados && ativos.isSuccess && !ativo;
  const arquivados = useCartoesArquivados({ ativo: procurarNosArquivados });
  const cartoes = procurarNosArquivados ? arquivados : ativos;

  if (cartoes.isPending) return <Carregando texto="Carregando cartão…" />;
  if (cartoes.isError) {
    return (
      <ErroAoCarregar
        mensagem={`Não foi possível carregar o cartão: ${mensagemErro(cartoes.error)}`}
        aoTentarDeNovo={() => cartoes.refetch()}
      />
    );
  }
  const cartao = ativo ?? cartoes.data.find((c) => c.id === cartaoId);
  if (cartao) return children(cartao);

  return (
    <Vazio>
      <p>
        {incluirArquivados
          ? 'Cartão não encontrado. Ele pode ter sido excluído.'
          : 'Cartão não encontrado. Ele pode ter sido arquivado ou excluído.'}
      </p>
      <LinkTexto to="/cartoes" className="mt-2 inline-block">
        Ver meus cartões
      </LinkTexto>
    </Vazio>
  );
}
