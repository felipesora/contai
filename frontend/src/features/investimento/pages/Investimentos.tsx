import { Link } from 'react-router-dom';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { SkeletonDeCards } from '@/components/ui/SkeletonDeCards';
import { Vazio } from '@/components/ui/Vazio';
import { ListaDeProdutos } from '@/features/investimento/components/ListaDeProdutos';
import { TotalInvestido } from '@/features/investimento/components/TotalInvestido';
import { useInvestimentos } from '@/features/investimento/hooks/useInvestimentos';
import { mensagemErro } from '@/lib/errosApi';
import { LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';

export function Investimentos() {
  const investimentos = useInvestimentos();

  return (
    <section className="space-y-6">
      <CabecalhoTela
        comValores
        titulo="Investimentos"
        subtitulo="O que você aplicou e quanto vale hoje."
        acoes={
          <>
            <Link to="/investimentos/novo" className={LINK_PRIMARIO}>
              Novo produto
            </Link>
            <Link to="/investimentos/arquivados" className={LINK_SECUNDARIO}>
              Produtos arquivados
            </Link>
          </>
        }
      />

      {investimentos.isPending && <SkeletonDeCards texto="Carregando investimentos…" />}

      {investimentos.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar os investimentos: ${mensagemErro(investimentos.error)}`}
          aoTentarDeNovo={() => investimentos.refetch()}
        />
      )}

      {investimentos.isSuccess && investimentos.data.produtos.length === 0 && (
        <Vazio>
          <p>Você ainda não tem produtos.</p>
          <LinkTexto to="/investimentos/novo" className="mt-2 inline-block">
            Cadastrar o primeiro produto
          </LinkTexto>
        </Vazio>
      )}

      {investimentos.isSuccess && investimentos.data.produtos.length > 0 && (
        <>
          <TotalInvestido total={investimentos.data.total} />
          <ListaDeProdutos produtos={investimentos.data.produtos} rotulo="Produtos ativos" />
        </>
      )}
    </section>
  );
}
