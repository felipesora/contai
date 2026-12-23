import { useNavigate } from 'react-router-dom';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { FormularioCartao } from '@/features/cartao/components/FormularioCartao';
import { SemConta } from '@/features/cartao/components/SemConta';
import { useCriarCartao } from '@/features/cartao/hooks/useCartoesEscrita';
import { contasQuePagam } from '@/features/cartao/lib/contasDoCartao';
import { paraCriar } from '@/features/cartao/lib/esquemasCartao';
import { useAviso } from '@/hooks/useAviso';
import { useContas } from '@/hooks/useContas';
import { mensagemErro } from '@/lib/errosApi';
import { COLUNA_COM_LATERAL } from '@/lib/estilos';

export function NovoCartao() {
  const navigate = useNavigate();
  const avisar = useAviso();
  const contas = useContas();
  const criar = useCriarCartao();
  const quePagam = contasQuePagam(contas.data ?? []);

  return (
    <section className={COLUNA_COM_LATERAL}>
      <CabecalhoTela titulo="Novo cartão" voltarPara="/cartoes" />

      {contas.isPending && <Carregando texto="Carregando contas…" />}
      {contas.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar as contas: ${mensagemErro(contas.error)}`}
          aoTentarDeNovo={() => contas.refetch()}
        />
      )}
      {contas.isSuccess &&
        (quePagam.length === 0 ? (
          <SemConta soInvestimento={contas.data.length > 0} />
        ) : (
          <FormularioCartao
            contas={quePagam}
            enviando={criar.isPending}
            erro={criar.error}
            textoBotao="Cadastrar cartão"
            aoEnviar={(form, faturas, aoErro) =>
              criar.mutate(paraCriar(form, faturas), {
                onSuccess: () => {
                  avisar(`Cartão ${form.nome} cadastrado.`);
                  navigate('/cartoes');
                },
                onError: aoErro,
              })
            }
          />
        ))}
    </section>
  );
}
