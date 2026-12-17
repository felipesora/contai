import { useNavigate, useParams } from 'react-router-dom';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import type { Conta } from '@/features/conta/api/contas';
import { CabecalhoTela } from '@/features/conta/components/CabecalhoTela';
import { ComConta } from '@/features/conta/components/ComConta';
import { FormularioTransferencia } from '@/features/conta/components/FormularioTransferencia';
import { useCriarTransferencia } from '@/features/conta/hooks/useContas';
import { useMes } from '@/hooks/useMes';
import { mesDaData } from '@/lib/datas';

export function NovaTransferencia() {
  const { contaId = '' } = useParams();
  return (
    <section className="max-w-lg space-y-6">
      <ComConta contaId={contaId}>
        {(conta, contas) => <Criar conta={conta} contas={contas} />}
      </ComConta>
    </section>
  );
}

function Criar({ conta, contas }: { conta: Conta; contas: Conta[] }) {
  const navigate = useNavigate();
  const { setMes } = useMes();
  const transferir = useCriarTransferencia();

  const cabecalho = (
    <CabecalhoTela
      titulo="Transferir"
      subtitulo="Entre as suas contas. Aplicação e resgate de investimento também são transferências."
      voltarPara={`/contas/${conta.id}`}
    />
  );

  if (contas.length < 2) {
    return (
      <>
        {cabecalho}
        <Vazio>
          <p>Para transferir, você precisa de pelo menos duas contas.</p>
          <LinkTexto to="/contas/nova" className="mt-2 inline-block">
            Criar outra conta
          </LinkTexto>
        </Vazio>
      </>
    );
  }

  return (
    <>
      {cabecalho}
      <FormularioTransferencia
        conta={conta}
        contas={contas}
        enviando={transferir.isPending}
        erro={transferir.error}
        textoBotao="Transferir"
        textoEnviando="Transferindo…"
        aoEnviar={(valores, aoErro) =>
          transferir.mutate(valores, {
            onSuccess: () => {
              setMes(mesDaData(valores.data));
              navigate(`/contas/${conta.id}`);
            },
            onError: aoErro,
          })
        }
      />
    </>
  );
}
