import { useParams } from 'react-router-dom';
import { ApiError } from '@/api/client';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Card } from '@/components/ui/Card';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import { NumerosDoProduto } from '@/features/investimento/components/NumerosDoProduto';
import { useInvestimento } from '@/features/investimento/hooks/useInvestimentos';
import { tipoEInstituicao } from '@/features/investimento/lib/textosInvestimento';
import { mensagemErro } from '@/lib/errosApi';
import { COLUNA_CENTRAL } from '@/lib/estilos';

/** O cabeçalho e os números. O histórico e as ações entram na #293. */
export function DetalheDoInvestimento() {
  const { produtoId = '' } = useParams();
  const { data: produto, isPending, error, refetch } = useInvestimento(produtoId);

  if (isPending) return <Carregando texto="Carregando produto…" />;
  if (error instanceof ApiError && error.status === 404) {
    return (
      <Vazio>
        <p>Produto não encontrado. Ele pode ter sido excluído.</p>
        <LinkTexto to="/investimentos" className="mt-2 inline-block">
          Ver meus investimentos
        </LinkTexto>
      </Vazio>
    );
  }
  if (!produto) {
    return (
      <ErroAoCarregar
        mensagem={`Não foi possível carregar o produto: ${mensagemErro(error)}`}
        aoTentarDeNovo={() => refetch()}
      />
    );
  }

  return (
    <section className={COLUNA_CENTRAL}>
      <CabecalhoTela
        comValores
        titulo={produto.nome}
        subtitulo={[tipoEInstituicao(produto), produto.arquivado && 'Arquivado']
          .filter(Boolean)
          .join(' · ')}
        voltarPara={produto.arquivado ? '/investimentos/arquivados' : '/investimentos'}
      />
      <Card className="p-5">
        <NumerosDoProduto produto={produto} />
      </Card>
    </section>
  );
}
