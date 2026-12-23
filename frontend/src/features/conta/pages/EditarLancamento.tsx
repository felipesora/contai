import { useLocation, useNavigate, useParams } from 'react-router-dom';
import type { Conta } from '@/api/contas';
import type { Lancamento } from '@/features/conta/api/contas';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { SoAplicacaoOuResgate } from '@/features/conta/components/SoAplicacaoOuResgate';
import { ComConta } from '@/features/conta/components/ComConta';
import { ComItemDoExtrato } from '@/features/conta/components/ComItemDoExtrato';
import { FormularioLancamento } from '@/features/conta/components/FormularioLancamento';
import { useEditarLancamento } from '@/features/conta/hooks/useContasEscrita';
import { useAviso } from '@/hooks/useAviso';
import { useMes } from '@/hooks/useMes';
import { destinoDeVolta } from '@/lib/voltarPara';
import { ehContaComum } from '@/lib/contaComum';
import { mesDaData } from '@/lib/datas';
import { COLUNA_CENTRAL } from '@/lib/estilos';

/** Rota: /contas/:contaId/lancamentos/:lancamentoId/editar?mes=AAAA-MM */
export function EditarLancamento() {
  const { contaId = '', lancamentoId = '' } = useParams();
  return (
    <section className={COLUNA_CENTRAL}>
      <ComConta contaId={contaId}>
        {(conta) =>
          !ehContaComum(conta) ? (
            <SoAplicacaoOuResgate conta={conta} />
          ) : (
            <ComItemDoExtrato
              conta={conta}
              // Transferência e saldo inicial não se editam por aqui
              encontrar={(l) =>
                l.id === lancamentoId && (l.tipo === 'RECEITA' || l.tipo === 'DESPESA')
              }
              naoEncontrado="Lançamento não encontrado. Ele pode ter sido excluído."
            >
              {(lancamento) => <Editar conta={conta} lancamento={lancamento} />}
            </ComItemDoExtrato>
          )
        }
      </ComConta>
    </section>
  );
}

function Editar({ conta, lancamento }: { conta: Conta; lancamento: Lancamento }) {
  const navigate = useNavigate();
  // Quem abriu a edição pela tela Lançamentos volta para ela; sem isso, volta para o extrato
  const voltarPara = destinoDeVolta(useLocation().state, `/contas/${conta.id}`);
  const { setMes } = useMes();
  const avisar = useAviso();
  const editar = useEditarLancamento(lancamento.id);

  return (
    <>
      <CabecalhoTela titulo="Editar lançamento" subtitulo={conta.nome} voltarPara={voltarPara} />
      <FormularioLancamento
        conta={conta}
        lancamento={lancamento}
        enviando={editar.isPending}
        erro={editar.error}
        textoBotao="Salvar alterações"
        // O categoriaId vai sempre: para a API, ausente tira a categoria do lançamento.
        aoEnviar={({ valor, data, descricao, categoriaId, incluidoNoSaldoInicial }, aoErro) =>
          editar.mutate(
            { valor, data, descricao, categoriaId, incluidoNoSaldoInicial },
            {
              onSuccess: () => {
                // A data pode ter mudado de mês: a tela de volta abre onde o lançamento está agora
                setMes(mesDaData(data));
                avisar('Lançamento alterado.');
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
