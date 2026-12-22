import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import type { Cartao } from '@/api/cartoes';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import type { ItemDaFatura } from '@/features/cartao/api/faturas';
import { ComCartao } from '@/features/cartao/components/ComCartao';
import { FormularioCompra } from '@/features/cartao/components/FormularioCompra';
import { useEditarCompra, useFatura } from '@/features/cartao/hooks/useFaturas';
import { useAviso } from '@/hooks/useAviso';
import { mensagemErro } from '@/lib/errosApi';
import { ehMes, type Mes } from '@/lib/mes';
import { COLUNA_CENTRAL } from '@/lib/estilos';

/**
 * Rota: /cartoes/:cartaoId/compras/:compraId/editar?fatura=AAAA-MM. Não existe GET de uma compra só: ela é buscada na
 * fatura que vem na URL, e por isso recarregar a página funciona.
 */
export function EditarCompra() {
  const { cartaoId = '', compraId = '' } = useParams();
  return (
    <section className={COLUNA_CENTRAL}>
      <ComCartao cartaoId={cartaoId}>
        {(cartao) => <ComCompra cartao={cartao} compraId={compraId} />}
      </ComCartao>
    </section>
  );
}

function ComCompra({ cartao, compraId }: { cartao: Cartao; compraId: string }) {
  const [parametros] = useSearchParams();
  const daUrl = parametros.get('fatura');
  const mes = ehMes(daUrl) ? daUrl : cartao.faturaAtual.mesReferencia;
  const fatura = useFatura(cartao.id, mes);

  if (fatura.isPending) return <Carregando texto="Carregando compra…" />;
  if (fatura.isError) {
    return (
      <ErroAoCarregar
        mensagem={`Não foi possível carregar a compra: ${mensagemErro(fatura.error)}`}
        aoTentarDeNovo={() => fatura.refetch()}
      />
    );
  }
  const item = fatura.data.itens.find((i) => i.compraId === compraId);
  if (item) return <Editar cartao={cartao} item={item} mes={mes} />;

  return (
    <Vazio>
      <p>Compra não encontrada. Ela pode ter sido excluída ou mudado de fatura.</p>
      <LinkTexto to={`/cartoes/${cartao.id}?fatura=${mes}`} className="mt-2 inline-block">
        Voltar à fatura
      </LinkTexto>
    </Vazio>
  );
}

function Editar({ cartao, item, mes }: { cartao: Cartao; item: ItemDaFatura; mes: Mes }) {
  const navigate = useNavigate();
  const avisar = useAviso();
  const editar = useEditarCompra(item.compraId, (compra) => {
    avisar(item.tipo === 'ESTORNO' ? 'Estorno alterado.' : 'Compra alterada.');
    // Volta para a fatura de onde veio, se a compra ainda tem parcela nela
    const continua = mes >= compra.primeiraFatura && mes <= compra.ultimaFatura;
    navigate(`/cartoes/${cartao.id}?fatura=${continua ? mes : compra.primeiraFatura}`);
  });

  return (
    <>
      <CabecalhoTela
        titulo={item.tipo === 'ESTORNO' ? 'Editar estorno' : 'Editar compra'}
        subtitulo={cartao.nome}
        voltarPara={`/cartoes/${cartao.id}?fatura=${mes}`}
      />
      <FormularioCompra
        cartaoId={cartao.id}
        item={item}
        enviando={editar.isPending}
        erro={editar.error}
        textoBotao="Salvar alterações"
        aoEnviar={({ valor, parcelas, data, descricao, categoriaId, mesFatura }, aoErro) =>
          editar.mutate(
            { valor, parcelas, data, descricao, categoriaId, mesFatura },
            { onError: aoErro },
          )
        }
      />
    </>
  );
}
