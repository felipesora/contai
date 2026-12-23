import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { SkeletonDeCards } from '@/components/ui/SkeletonDeCards';
import { Vazio } from '@/components/ui/Vazio';
import { ListaDeProdutos } from '@/features/investimento/components/ListaDeProdutos';
import { useInvestimentosArquivados } from '@/features/investimento/hooks/useInvestimentos';
import { mensagemErro } from '@/lib/errosApi';

export function InvestimentosArquivados() {
  const investimentos = useInvestimentosArquivados();

  return (
    <section className="space-y-6">
      <CabecalhoTela
        comValores
        titulo="Produtos arquivados"
        subtitulo="Ficam fora do total investido e só para consulta."
        voltarPara="/investimentos"
      />

      {investimentos.isPending && <SkeletonDeCards texto="Carregando produtos arquivados…" />}

      {investimentos.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar os produtos arquivados: ${mensagemErro(investimentos.error)}`}
          aoTentarDeNovo={() => investimentos.refetch()}
        />
      )}

      {investimentos.isSuccess &&
        (investimentos.data.produtos.length === 0 ? (
          <Vazio>Você não tem produtos arquivados.</Vazio>
        ) : (
          <ListaDeProdutos produtos={investimentos.data.produtos} rotulo="Produtos arquivados" />
        ))}
    </section>
  );
}
