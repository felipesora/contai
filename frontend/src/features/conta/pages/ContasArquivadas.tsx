import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { SkeletonDeCards } from '@/components/ui/SkeletonDeCards';
import { Vazio } from '@/components/ui/Vazio';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { ListaDeContas } from '@/features/conta/components/ListaDeContas';
import { useContasArquivadas } from '@/features/conta/hooks/useContasEscrita';
import { mensagemErro } from '@/lib/errosApi';

export function ContasArquivadas() {
  const contas = useContasArquivadas();

  return (
    <section className="space-y-6">
      <CabecalhoTela
        comValores
        titulo="Contas arquivadas"
        subtitulo="Ficam fora do saldo disponível e só para consulta. Abra uma para desarquivar."
        voltarPara="/contas"
      />

      {contas.isPending && <SkeletonDeCards texto="Carregando contas arquivadas…" />}

      {contas.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar as contas arquivadas: ${mensagemErro(contas.error)}`}
          aoTentarDeNovo={() => contas.refetch()}
        />
      )}

      {contas.isSuccess && contas.data.length === 0 && (
        <Vazio>Você não tem contas arquivadas.</Vazio>
      )}

      {contas.isSuccess && contas.data.length > 0 && (
        <ListaDeContas contas={contas.data} rotulo="Contas arquivadas" />
      )}
    </section>
  );
}
