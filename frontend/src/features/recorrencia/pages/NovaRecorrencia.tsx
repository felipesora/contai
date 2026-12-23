import { useNavigate } from 'react-router-dom';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { FormularioRecorrencia } from '@/features/recorrencia/components/FormularioRecorrencia';
import { SemConta } from '@/features/recorrencia/components/SemConta';
import { useCriarRecorrencia } from '@/features/recorrencia/hooks/useRecorrencias';
import { useAviso } from '@/hooks/useAviso';
import { useContas } from '@/hooks/useContas';
import { ehContaComum } from '@/lib/contaComum';
import { mensagemErro } from '@/lib/errosApi';
import { COLUNA_CENTRAL } from '@/lib/estilos';

export function NovaRecorrencia() {
  const navigate = useNavigate();
  const avisar = useAviso();
  const contas = useContas();
  const criar = useCriarRecorrencia();

  return (
    <section className={COLUNA_CENTRAL}>
      <CabecalhoTela titulo="Nova recorrência" voltarPara="/recorrencias" />

      {contas.isPending && <Carregando texto="Carregando contas…" />}
      {contas.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar as contas: ${mensagemErro(contas.error)}`}
          aoTentarDeNovo={() => contas.refetch()}
        />
      )}
      {contas.isSuccess &&
        (!contas.data.some(ehContaComum) ? (
          <SemConta soInvestimento={contas.data.length > 0} />
        ) : (
          <FormularioRecorrencia
            contas={contas.data}
            enviando={criar.isPending}
            erro={criar.error}
            textoBotao="Criar recorrência"
            aoEnviar={(dados, aoErro) =>
              criar.mutate(dados, {
                onSuccess: () => {
                  avisar(`Recorrência ${dados.nome} criada.`);
                  navigate('/recorrencias');
                },
                onError: aoErro,
              })
            }
          />
        ))}
    </section>
  );
}
