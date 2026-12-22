import { useLocation, useNavigate, useParams } from 'react-router-dom';
import type { Cartao } from '@/api/cartoes';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { ComCartao } from '@/features/cartao/components/ComCartao';
import { FormularioCompra } from '@/features/cartao/components/FormularioCompra';
import { useCriarCompra } from '@/features/cartao/hooks/useFaturas';
import { estornoDoEstado } from '@/features/cartao/lib/esquemasCompra';
import { avisoDaCompraNova } from '@/features/cartao/lib/textosFatura';
import { useAviso } from '@/hooks/useAviso';
import { useCategorias } from '@/hooks/useCategorias';
import { destinoDeVolta } from '@/lib/voltarPara';
import { COLUNA_CENTRAL } from '@/lib/estilos';

export function NovaCompra() {
  const { cartaoId = '' } = useParams();
  return (
    <section className={COLUNA_CENTRAL}>
      <ComCartao cartaoId={cartaoId}>{(cartao) => <Criar cartao={cartao} />}</ComCartao>
    </section>
  );
}

function Criar({ cartao }: { cartao: Cartao }) {
  const navigate = useNavigate();
  const avisar = useAviso();
  const categorias = useCategorias();
  const criar = useCriarCompra(cartao.id, (compra, dados) => {
    avisar(avisoDaCompraNova(dados, compra.primeiraFatura));
    // Abre a fatura em que a compra caiu, para ela aparecer na lista
    navigate(`/cartoes/${cartao.id}?fatura=${compra.primeiraFatura}`);
  });

  const estado = useLocation().state;
  const estorno = estornoDoEstado(estado);
  // Quem escolheu o cartão no Novo lançamento volta para lá
  const voltarPara = destinoDeVolta(estado, `/cartoes/${cartao.id}`);
  // Categoria arquivada não vale em registro novo: só entra se ainda está entre as ativas
  const categoriaAtiva = categorias.data?.some((c) => c.id === estorno?.categoriaId);
  const esperando = estorno !== undefined && categorias.isPending;

  return (
    <>
      <CabecalhoTela
        titulo={estorno ? 'Registrar estorno' : 'Nova compra'}
        subtitulo={cartao.nome}
        voltarPara={voltarPara}
      />
      {!estorno && (
        <p className="text-sm text-texto-suave">
          Já está pagando essa compra?{' '}
          <LinkTexto to={`/cartoes/${cartao.id}/compras/em-andamento`}>
            Cadastre só o que falta.
          </LinkTexto>
        </p>
      )}
      {esperando ? (
        <Carregando texto="Carregando categorias…" />
      ) : (
        <FormularioCompra
          cartao={cartao}
          estorno={
            estorno && { ...estorno, categoriaId: categoriaAtiva ? estorno.categoriaId : null }
          }
          enviando={criar.isPending}
          erro={criar.error}
          textoBotao="Salvar"
          aoEnviar={(dados, aoErro) => criar.mutate(dados, { onError: aoErro })}
        />
      )}
    </>
  );
}
