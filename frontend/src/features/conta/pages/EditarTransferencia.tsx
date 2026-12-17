import { useNavigate, useParams } from 'react-router-dom';
import type { Conta, Lancamento } from '@/features/conta/api/contas';
import { CabecalhoTela } from '@/features/conta/components/CabecalhoTela';
import { ComConta } from '@/features/conta/components/ComConta';
import { ComItemDoExtrato } from '@/features/conta/components/ComItemDoExtrato';
import { FormularioTransferencia } from '@/features/conta/components/FormularioTransferencia';
import { useEditarTransferencia } from '@/features/conta/hooks/useContas';
import { useMes } from '@/hooks/useMes';
import { mesDaData } from '@/lib/datas';

/** Rota: /contas/:contaId/transferencias/:transferenciaId/editar?mes=AAAA-MM */
export function EditarTransferencia() {
  const { contaId = '', transferenciaId = '' } = useParams();
  return (
    <section className="max-w-lg space-y-6">
      <ComConta contaId={contaId}>
        {(conta, contas) => (
          <ComItemDoExtrato
            conta={conta}
            encontrar={(l) => l.tipo === 'TRANSFERENCIA' && l.transferenciaId === transferenciaId}
            naoEncontrado="Transferência não encontrada. Ela pode ter sido excluída."
          >
            {(linha) => <Editar conta={conta} contas={contas} linha={linha} />}
          </ComItemDoExtrato>
        )}
      </ComConta>
    </section>
  );
}

function Editar({ conta, contas, linha }: { conta: Conta; contas: Conta[]; linha: Lancamento }) {
  const navigate = useNavigate();
  const { setMes } = useMes();
  const editar = useEditarTransferencia(linha.transferenciaId!);

  return (
    <>
      <CabecalhoTela
        titulo="Editar transferência"
        subtitulo="A mudança vale para as duas contas."
        voltarPara={`/contas/${conta.id}`}
      />
      <FormularioTransferencia
        conta={conta}
        contas={contas}
        linha={linha}
        enviando={editar.isPending}
        erro={editar.error}
        textoBotao="Salvar alterações"
        textoEnviando="Salvando…"
        aoEnviar={({ valor, data, descricao }, aoErro) =>
          editar.mutate(
            { valor, data, descricao },
            {
              onSuccess: () => {
                setMes(mesDaData(data));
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
