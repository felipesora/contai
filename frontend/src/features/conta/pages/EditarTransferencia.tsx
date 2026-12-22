import { useLocation, useNavigate, useParams } from 'react-router-dom';
import type { Conta } from '@/api/contas';
import type { Lancamento } from '@/features/conta/api/contas';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { ComConta } from '@/features/conta/components/ComConta';
import { ComItemDoExtrato } from '@/features/conta/components/ComItemDoExtrato';
import { FormularioTransferencia } from '@/features/conta/components/FormularioTransferencia';
import { useEditarTransferencia } from '@/features/conta/hooks/useContasEscrita';
import { useAviso } from '@/hooks/useAviso';
import { useMes } from '@/hooks/useMes';
import { destinoDeVolta } from '@/lib/voltarPara';
import { mesDaData } from '@/lib/datas';
import { COLUNA_CENTRAL } from '@/lib/estilos';

/** Rota: /contas/:contaId/transferencias/:transferenciaId/editar?mes=AAAA-MM */
export function EditarTransferencia() {
  const { contaId = '', transferenciaId = '' } = useParams();
  return (
    <section className={COLUNA_CENTRAL}>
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
  // Quem abriu a edição pela tela Lançamentos volta para ela; sem isso, volta para o extrato
  const voltarPara = destinoDeVolta(useLocation().state, `/contas/${conta.id}`);
  const { setMes } = useMes();
  const avisar = useAviso();
  const editar = useEditarTransferencia(linha.transferenciaId!);

  return (
    <>
      <CabecalhoTela
        titulo="Editar transferência"
        subtitulo="A mudança vale para as duas contas."
        voltarPara={voltarPara}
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
                avisar('Transferência alterada.');
                navigate(voltarPara);
              },
              onError: aoErro,
            },
          )
        }
      />
    </>
  );
}
