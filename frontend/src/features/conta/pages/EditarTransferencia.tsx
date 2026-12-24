import { useLocation, useNavigate, useParams } from 'react-router-dom';
import type { Conta } from '@/api/contas';
import type { Lancamento } from '@/features/conta/api/contas';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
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

const NAO_ENCONTRADA = 'Transferência não encontrada. Ela pode ter sido excluída.';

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
            naoEncontrado={NAO_ENCONTRADA}
          >
            {(linha) =>
              linha.produtoId ? (
                <SoNoProduto produtoId={linha.produtoId} />
              ) : (
                <ComOutraLinha conta={conta} contas={contas} linha={linha} />
              )
            }
          </ComItemDoExtrato>
        )}
      </ComConta>
    </section>
  );
}

/** Para quem abre pelo endereço antigo: a API só edita aplicação e resgate pelo produto (ADR 0030). */
function SoNoProduto({ produtoId }: { produtoId: string }) {
  return (
    <Vazio>
      <p>Aplicação e resgate se editam no histórico do produto.</p>
      <LinkTexto to={`/investimentos/${produtoId}`} className="mt-2 inline-block">
        Ver o produto
      </LinkTexto>
    </Vazio>
  );
}

type PropsEditar = { conta: Conta; contas: Conta[]; linha: Lancamento; outraLinha?: Lancamento };

/**
 * A resposta de "já estava no saldo?" é de cada conta, e o extrato só traz a linha da conta dele: a outra vem do extrato
 * da outra conta. Arquivada, ela fica de fora, porque a API recusa a edição.
 */
function ComOutraLinha({ conta, contas, linha }: PropsEditar) {
  const outraConta = contas.find((c) => c.id === linha.outraConta?.id);
  if (!outraConta) return <Editar conta={conta} contas={contas} linha={linha} />;
  return (
    <ComItemDoExtrato
      conta={outraConta}
      encontrar={(l) => l.transferenciaId === linha.transferenciaId}
      naoEncontrado={NAO_ENCONTRADA}
    >
      {(outraLinha) => (
        <Editar conta={conta} contas={contas} linha={linha} outraLinha={outraLinha} />
      )}
    </ComItemDoExtrato>
  );
}

function Editar({ conta, contas, linha, outraLinha }: PropsEditar) {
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
        outraLinha={outraLinha}
        enviando={editar.isPending}
        erro={editar.error}
        textoBotao="Salvar alterações"
        textoEnviando="Salvando…"
        aoEnviar={(
          { valor, data, descricao, incluidoNoSaldoDaOrigem, incluidoNoSaldoDoDestino },
          aoErro,
        ) =>
          editar.mutate(
            { valor, data, descricao, incluidoNoSaldoDaOrigem, incluidoNoSaldoDoDestino },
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
