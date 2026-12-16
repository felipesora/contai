import { useNavigate, useParams } from 'react-router-dom';
import type { Conta } from '@/features/conta/api/contas';
import { CabecalhoTela } from '@/features/conta/components/CabecalhoTela';
import { ComConta } from '@/features/conta/components/ComConta';
import { FormularioLancamento } from '@/features/conta/components/FormularioLancamento';
import { useCriarLancamento } from '@/features/conta/hooks/useContas';
import { useMes } from '@/hooks/useMes';
import { mesDaData } from '@/lib/datas';

export function NovoLancamento() {
  const { contaId = '' } = useParams();
  return (
    <section className="max-w-lg space-y-6">
      <ComConta contaId={contaId}>{(conta) => <Criar conta={conta} />}</ComConta>
    </section>
  );
}

function Criar({ conta }: { conta: Conta }) {
  const navigate = useNavigate();
  const { setMes } = useMes();
  const criar = useCriarLancamento();

  return (
    <>
      <CabecalhoTela
        titulo="Novo lançamento"
        subtitulo={conta.nome}
        voltarPara={`/contas/${conta.id}`}
      />
      <FormularioLancamento
        conta={conta}
        enviando={criar.isPending}
        erro={criar.error}
        textoBotao="Salvar lançamento"
        aoEnviar={(valores, aoErro) =>
          criar.mutate(
            { contaId: conta.id, ...valores },
            {
              onSuccess: () => {
                // Volta para o extrato já no mês do lançamento, para ele aparecer na lista.
                setMes(mesDaData(valores.data));
                navigate(`/contas/${conta.id}`);
              },
              onError: aoErro,
            },
          )
        }
      />
    </>
  );
}
