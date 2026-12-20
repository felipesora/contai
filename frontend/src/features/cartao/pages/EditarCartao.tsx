import { useNavigate, useParams } from 'react-router-dom';
import type { Cartao } from '@/api/cartoes';
import type { Conta } from '@/api/contas';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import { FormularioCartao } from '@/features/cartao/components/FormularioCartao';
import { useEditarCartao } from '@/features/cartao/hooks/useCartoesEscrita';
import { contasQuePagam } from '@/features/cartao/lib/contasDoCartao';
import { paraEditar } from '@/features/cartao/lib/esquemasCartao';
import { useCartoes } from '@/hooks/useCartoes';
import { useContas } from '@/hooks/useContas';
import { mensagemErro } from '@/lib/errosApi';

/** Busca o cartão da URL na lista dos ativos: a API não tem GET de um só, e o arquivado não se edita. */
export function EditarCartao() {
  const { cartaoId = '' } = useParams();
  const cartoes = useCartoes();
  const contas = useContas();
  const comErro = cartoes.isError ? cartoes : contas.isError ? contas : null;
  const cartao = cartoes.data?.find((c) => c.id === cartaoId);

  return (
    <section className="max-w-lg space-y-6">
      {comErro ? (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar o cartão: ${mensagemErro(comErro.error)}`}
          aoTentarDeNovo={() => {
            if (cartoes.isError) cartoes.refetch();
            if (contas.isError) contas.refetch();
          }}
        />
      ) : !cartoes.isSuccess || !contas.isSuccess ? (
        <Carregando texto="Carregando cartão…" />
      ) : cartao ? (
        <Editar cartao={cartao} contas={contas.data} />
      ) : (
        <Vazio>
          <p>Cartão não encontrado. Ele pode ter sido arquivado ou excluído.</p>
          <LinkTexto to="/cartoes" className="mt-2 inline-block">
            Ver meus cartões
          </LinkTexto>
        </Vazio>
      )}
    </section>
  );
}

function Editar({ cartao, contas }: { cartao: Cartao; contas: Conta[] }) {
  const navigate = useNavigate();
  const editar = useEditarCartao(cartao.id);

  return (
    <>
      <CabecalhoTela titulo="Editar cartão" subtitulo={cartao.nome} voltarPara="/cartoes" />
      <FormularioCartao
        contas={contasQuePagam(contas)}
        cartao={cartao}
        enviando={editar.isPending}
        erro={editar.error}
        textoBotao="Salvar cartão"
        aoEnviar={(form, _faturas, aoErro) =>
          editar.mutate(paraEditar(form), {
            onSuccess: () => navigate('/cartoes'),
            onError: aoErro,
          })
        }
      />
    </>
  );
}
