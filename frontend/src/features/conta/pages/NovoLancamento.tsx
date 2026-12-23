import { useNavigate, useParams } from 'react-router-dom';
import type { Conta } from '@/api/contas';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { SoAplicacaoOuResgate } from '@/features/conta/components/SoAplicacaoOuResgate';
import { ComConta } from '@/features/conta/components/ComConta';
import { FormularioLancamento } from '@/features/conta/components/FormularioLancamento';
import { useCriarLancamento } from '@/features/conta/hooks/useContasEscrita';
import { avisoDoLancamento } from '@/features/conta/lib/regrasConta';
import { useAviso } from '@/hooks/useAviso';
import { useMes } from '@/hooks/useMes';
import { ehContaComum } from '@/lib/contaComum';
import { mesDaData } from '@/lib/datas';
import { COLUNA_CENTRAL } from '@/lib/estilos';

export function NovoLancamento() {
  const { contaId = '' } = useParams();
  return (
    <section className={COLUNA_CENTRAL}>
      <ComConta contaId={contaId}>
        {(conta) =>
          ehContaComum(conta) ? <Criar conta={conta} /> : <SoAplicacaoOuResgate conta={conta} />
        }
      </ComConta>
    </section>
  );
}

function Criar({ conta }: { conta: Conta }) {
  const navigate = useNavigate();
  const avisar = useAviso();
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
                avisar(avisoDoLancamento(valores.tipo));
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
