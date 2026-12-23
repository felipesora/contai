import { useNavigate, useParams } from 'react-router-dom';
import type { Cartao } from '@/api/cartoes';
import type { Conta } from '@/api/contas';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { ComCartao } from '@/features/cartao/components/ComCartao';
import { FormularioCartao } from '@/features/cartao/components/FormularioCartao';
import { useEditarCartao } from '@/features/cartao/hooks/useCartoesEscrita';
import { contasQuePagam } from '@/features/cartao/lib/contasDoCartao';
import { paraEditar } from '@/features/cartao/lib/esquemasCartao';
import { useAviso } from '@/hooks/useAviso';
import { useContas } from '@/hooks/useContas';
import { mensagemErro } from '@/lib/errosApi';
import { COLUNA_COM_LATERAL } from '@/lib/estilos';

export function EditarCartao() {
  const { cartaoId = '' } = useParams();
  return (
    <section className={COLUNA_COM_LATERAL}>
      <ComCartao cartaoId={cartaoId}>{(cartao) => <ComContas cartao={cartao} />}</ComCartao>
    </section>
  );
}

function ComContas({ cartao }: { cartao: Cartao }) {
  const contas = useContas();
  if (contas.isPending) return <Carregando texto="Carregando contas…" />;
  if (contas.isError) {
    return (
      <ErroAoCarregar
        mensagem={`Não foi possível carregar as contas: ${mensagemErro(contas.error)}`}
        aoTentarDeNovo={() => contas.refetch()}
      />
    );
  }
  return <Editar cartao={cartao} contas={contas.data} />;
}

function Editar({ cartao, contas }: { cartao: Cartao; contas: Conta[] }) {
  const navigate = useNavigate();
  const avisar = useAviso();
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
            onSuccess: () => {
              avisar(`Cartão ${form.nome} alterado.`);
              navigate('/cartoes');
            },
            onError: aoErro,
          })
        }
      />
    </>
  );
}
