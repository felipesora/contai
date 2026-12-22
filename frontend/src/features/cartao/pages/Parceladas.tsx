import { Link, useLocation, useParams } from 'react-router-dom';
import type { Cartao } from '@/api/cartoes';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Card } from '@/components/ui/Card';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { SkeletonDeLista } from '@/components/ui/Skeleton';
import { Valor } from '@/components/ui/Valor';
import { Vazio } from '@/components/ui/Vazio';
import type { Parceladas as Lista } from '@/features/cartao/api/faturas';
import { ComCartao } from '@/features/cartao/components/ComCartao';
import { LinhaDaParcelada } from '@/features/cartao/components/LinhaDaParcelada';
import { useParceladas } from '@/features/cartao/hooks/useFaturas';
import { negar } from '@/lib/dinheiro';
import { mensagemErro } from '@/lib/errosApi';
import { LINK_SECUNDARIO } from '@/lib/estilos';
import { destinoDeVolta, estadoDeVolta } from '@/lib/voltarPara';

export function Parceladas() {
  const { cartaoId = '' } = useParams();
  return (
    <section className="space-y-6">
      <ComCartao cartaoId={cartaoId} incluirArquivados>
        {(cartao) => <Tela cartao={cartao} />}
      </ComCartao>
    </section>
  );
}

function Tela({ cartao }: { cartao: Cartao }) {
  const estado: unknown = useLocation().state;
  const parceladas = useParceladas(cartao.id);

  return (
    <>
      <CabecalhoTela
        comValores
        titulo="Compras parceladas"
        subtitulo={cartao.nome}
        voltarPara={destinoDeVolta(estado, `/cartoes/${cartao.id}`, cartao.id)}
      />

      {parceladas.isPending && <SkeletonDeLista texto="Carregando compras parceladas…" />}
      {parceladas.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar as compras parceladas: ${mensagemErro(parceladas.error)}`}
          aoTentarDeNovo={() => parceladas.refetch()}
        />
      )}
      {parceladas.isSuccess && <Conteudo cartao={cartao} lista={parceladas.data} />}
    </>
  );
}

function Conteudo({ cartao, lista }: { cartao: Cartao; lista: Lista }) {
  // O cartão arquivado não recebe compras
  const cadastrar = !cartao.arquivado && (
    <Link
      to={`/cartoes/${cartao.id}/compras/em-andamento`}
      state={estadoDeVolta('parceladas')}
      className={LINK_SECUNDARIO}
    >
      Cadastrar parcelada em andamento
    </Link>
  );
  const quantas = lista.compras.length;
  if (quantas === 0) {
    return (
      <Vazio>
        <p>Nenhuma compra parcelada em andamento neste cartão.</p>
        {cadastrar && <div className="mt-4">{cadastrar}</div>}
      </Vazio>
    );
  }

  return (
    <>
      <div className="space-y-1">
        <p data-testid="total-das-parceladas">
          Falta pagar <Valor valor={negar(lista.totalRestante)} className="font-bold" neutro /> em{' '}
          {quantas === 1 ? '1 compra' : `${quantas} compras`}
        </p>
        <p className="text-sm text-texto-suave">Os estornos não são descontados aqui.</p>
      </div>
      <Card como="ul" aria-label="Compras parceladas" className="divide-y divide-borda">
        {lista.compras.map((compra) => (
          <LinhaDaParcelada key={compra.compraId} cartaoId={cartao.id} compra={compra} />
        ))}
      </Card>
      {cadastrar}
    </>
  );
}
