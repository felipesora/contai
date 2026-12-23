import { useNavigate } from 'react-router-dom';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { FormularioInvestimento } from '@/features/investimento/components/FormularioInvestimento';
import { useCriarInvestimento } from '@/features/investimento/hooks/useInvestimentos';
import { useAviso } from '@/hooks/useAviso';
import { useContas } from '@/hooks/useContas';
import { mensagemErro } from '@/lib/errosApi';
import { COLUNA_CENTRAL } from '@/lib/estilos';

export function NovoInvestimento() {
  const navigate = useNavigate();
  const avisar = useAviso();
  const contas = useContas();
  const criar = useCriarInvestimento();

  return (
    <section className={COLUNA_CENTRAL}>
      <CabecalhoTela
        titulo="Novo produto"
        subtitulo="Um produto para cada investimento. Dois CDBs com vencimentos diferentes são dois produtos."
        voltarPara="/investimentos"
      />

      {contas.isPending && <Carregando texto="Carregando contas…" />}
      {contas.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar as contas: ${mensagemErro(contas.error)}`}
          aoTentarDeNovo={() => contas.refetch()}
        />
      )}
      {contas.isSuccess && (
        <FormularioInvestimento
          contas={contas.data}
          enviando={criar.isPending}
          erro={criar.error}
          aoEnviar={(dados, aoErro) =>
            criar.mutate(dados, {
              onSuccess: (produto) => {
                avisar(`Produto ${produto.nome} criado.`);
                navigate(`/investimentos/${produto.id}`);
              },
              onError: aoErro,
            })
          }
        />
      )}
    </section>
  );
}
