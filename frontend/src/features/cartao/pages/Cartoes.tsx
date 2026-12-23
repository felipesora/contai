import { Link } from 'react-router-dom';
import type { Cartao, FaturaResumida } from '@/api/cartoes';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { SkeletonDeCards } from '@/components/ui/SkeletonDeCards';
import { Vazio } from '@/components/ui/Vazio';
import { DialogoPagarFatura } from '@/components/dialogos/DialogoPagarFatura';
import { DialogosDoCartao, type Dialogo } from '@/features/cartao/components/DialogosDoCartao';
import { ItemCartao } from '@/features/cartao/components/ItemCartao';
import { SemConta } from '@/features/cartao/components/SemConta';
import { contasQuePagam } from '@/features/cartao/lib/contasDoCartao';
import { useAviso } from '@/hooks/useAviso';
import { useCartoes } from '@/hooks/useCartoes';
import { useContas } from '@/hooks/useContas';
import { useDialogoDaLista } from '@/hooks/useDialogoDaLista';
import { mensagemErro } from '@/lib/errosApi';
import { LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';
import { formatarMes } from '@/lib/mes';

type Pagamento = { acao: 'pagar'; cartao: Cartao; fatura: FaturaResumida };

export function Cartoes() {
  const cartoes = useCartoes();
  const contas = useContas();
  const avisar = useAviso();
  const { dialogo, abrir, fechar, concluir, tituloDaLista } = useDialogoDaLista<
    Dialogo | Pagamento
  >();

  // As contas só decidem qual vazio mostrar: com cartões, o erro delas não atrapalha a lista
  const vazia = cartoes.isSuccess && cartoes.data.length === 0;
  const consultaComErro = cartoes.isError ? cartoes : vazia && contas.isError ? contas : null;
  const carregando = !consultaComErro && (cartoes.isPending || (vazia && contas.isPending));
  const semConta = contas.isSuccess && contasQuePagam(contas.data).length === 0;

  return (
    <section className="space-y-6">
      <CabecalhoTela
        comValores
        titulo="Cartões"
        subtitulo="Quanto já tem em cada fatura."
        acoes={
          <>
            <Link to="/cartoes/novo" className={LINK_PRIMARIO}>
              Novo cartão
            </Link>
            <Link to="/cartoes/arquivados" className={LINK_SECUNDARIO}>
              Cartões arquivados
            </Link>
          </>
        }
      />

      {carregando && <SkeletonDeCards texto="Carregando cartões…" cards={2} />}

      {consultaComErro && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar os cartões: ${mensagemErro(consultaComErro.error)}`}
          aoTentarDeNovo={() => consultaComErro.refetch()}
        />
      )}

      {/* Também sem cartões: é para onde vai o foco depois de excluir o último */}
      {cartoes.isSuccess && (
        <h2 ref={tituloDaLista} tabIndex={-1} className="sr-only">
          Seus cartões
        </h2>
      )}
      {vazia && semConta && <SemConta soInvestimento={contas.data.length > 0} />}
      {vazia && contas.isSuccess && !semConta && (
        <Vazio>
          <p>Você ainda não tem cartões.</p>
          <LinkTexto to="/cartoes/novo" className="mt-2 inline-block">
            Cadastrar o primeiro cartão
          </LinkTexto>
        </Vazio>
      )}

      {cartoes.isSuccess && cartoes.data.length > 0 && (
        // O desenho do cartão ocupa a largura do card: as colunas vêm do espaço que há, para ele não ficar enorme
        <ul
          aria-label="Cartões"
          className="grid grid-cols-[repeat(auto-fill,minmax(min(100%,19rem),1fr))] items-start gap-4"
        >
          {cartoes.data.map((cartao) => (
            <ItemCartao
              key={cartao.id}
              cartao={cartao}
              aoPagar={(fatura) => abrir({ acao: 'pagar', cartao, fatura })}
              aoArquivar={() => abrir({ acao: 'arquivar', cartao })}
              aoExcluir={() => abrir({ acao: 'excluir', cartao })}
            />
          ))}
        </ul>
      )}

      {dialogo?.acao === 'pagar' && (
        <DialogoPagarFatura
          cartao={dialogo.cartao}
          // Se o pagamento é recusado, a lista recarrega, e o diálogo mostra o total novo
          fatura={faturaDeAgora(cartoes.data, dialogo)}
          aoFechar={fechar}
          aoConcluir={() => {
            avisar(`Fatura de ${formatarMes(dialogo.fatura.mesReferencia)} paga.`);
            concluir();
          }}
        />
      )}
      {dialogo && dialogo.acao !== 'pagar' && (
        <DialogosDoCartao
          key={dialogo.cartao.id}
          dialogo={dialogo}
          aoTrocar={abrir}
          aoFechar={fechar}
          aoConcluir={concluir}
        />
      )}
    </section>
  );
}

/** Já paga em outra aba, ela sai da lista: fica a de quando o diálogo abriu, com o motivo da recusa. */
function faturaDeAgora(cartoes: Cartao[] | undefined, { cartao, fatura }: Pagamento) {
  const atual = cartoes?.find((c) => c.id === cartao.id);
  return atual?.aPagar.find((f) => f.mesReferencia === fatura.mesReferencia) ?? fatura;
}
