import { useState } from 'react';
import { zodResolver } from '@hookform/resolvers/zod';
import { useForm, useWatch } from 'react-hook-form';
import type { Cartao } from '@/api/cartoes';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { Nota } from '@/components/ui/Nota';
import { Skeleton } from '@/components/ui/Skeleton';
import type { PedidoDeCompra } from '@/features/painel/api/possoComprar';
import { CardDaResposta } from '@/features/painel/components/CardDaResposta';
import { DetalhesDaResposta } from '@/features/painel/components/DetalhesDaResposta';
import { AreaCarregando } from '@/features/painel/components/Esqueletos';
import { FormularioDaCompra } from '@/features/painel/components/FormularioDaCompra';
import { SemConta } from '@/features/painel/components/SemConta';
import { usePossoComprar } from '@/features/painel/hooks/usePossoComprar';
import {
  COMPRA_VAZIA,
  esquemaDaCompra,
  lerPedido,
  mesmoPedido,
  type FormDaCompra,
} from '@/features/painel/lib/esquemaPossoComprar';
import { GRADE_DA_COMPRA } from '@/features/painel/lib/grades';
import { respostaPrincipal } from '@/features/painel/lib/textosPossoComprar';
import { useCartoes } from '@/hooks/useCartoes';
import { useContas } from '@/hooks/useContas';
import { hojeEmSaoPaulo } from '@/lib/datas';
import { mensagemErro } from '@/lib/errosApi';

/** Se uma compra cabe e como pagar (ADR 0031). Toda conta vem da API: a tela só escreve e desenha. */
export function PossoComprar() {
  const contas = useContas();
  const cartoes = useCartoes();
  const semConta = contas.isSuccess && contas.data.length === 0;

  return (
    <section className="space-y-5">
      <CabecalhoTela
        titulo="Posso comprar?"
        subtitulo="Veja se a compra cabe e qual a melhor forma de pagar."
        comValores
      />
      {semConta ? (
        <SemConta />
      ) : contas.isPending || cartoes.isPending ? (
        <AreaCarregando texto="Carregando seus cartões…">
          <Skeleton className="h-44 rounded-card" />
        </AreaCarregando>
      ) : cartoes.data ? (
        <Avaliacao cartoes={cartoes.data} />
      ) : (
        // Sem a lista, a tela diria "Cadastre um cartão" a quem já tem um
        <ErroAoCarregar
          mensagem={`Não foi possível carregar seus cartões: ${mensagemErro(cartoes.error)}`}
          aoTentarDeNovo={() => cartoes.refetch()}
        />
      )}
    </section>
  );
}

function Avaliacao({ cartoes }: { cartoes: Cartao[] }) {
  const form = useForm<FormDaCompra>({
    resolver: zodResolver(esquemaDaCompra),
    defaultValues: { ...COMPRA_VAZIA, cartaoId: cartoes.at(0)?.id ?? '' },
  });
  const digitado = useWatch({ control: form.control }) as FormDaCompra;
  const [pedido, setPedido] = useState<PedidoDeCompra | null>(null);
  const [comparada, setComparada] = useState<number | null>(null);
  const consulta = usePossoComprar(pedido);
  const hoje = hojeEmSaoPaulo();

  const buscando = pedido !== null && !consulta.data && (consulta.isPending || consulta.isFetching);
  const resposta = !consulta.isError && consulta.data;
  const desatualizada = Boolean(resposta) && !mesmoPedido(lerPedido(digitado, cartoes), pedido);

  async function avaliar() {
    const novo = lerPedido(form.getValues(), cartoes);
    setComparada(null);
    if (mesmoPedido(novo, pedido)) await consulta.refetch();
    else setPedido(novo);
  }

  return (
    <>
      <FormularioDaCompra
        form={form}
        cartoes={cartoes}
        avaliando={buscando || form.formState.isSubmitting}
        aoAvaliar={avaliar}
      />
      {desatualizada && (
        <Nota>
          Você mudou a compra, e a resposta abaixo está desatualizada: ela é da avaliação anterior.
          Avalie de novo.
        </Nota>
      )}
      <div className={`space-y-5 ${desatualizada ? 'opacity-45' : ''}`}>
        {/* Sempre na página: o leitor de tela só anuncia o que muda dentro de uma região que já existia */}
        <div role="status">
          {buscando && <Esqueleto />}
          {resposta && pedido && (
            <CardDaResposta {...respostaPrincipal(resposta, pedido.valor, hoje)} />
          )}
        </div>
        {consulta.isError && !buscando && (
          <ErroAoCarregar
            mensagem={`Não foi possível avaliar a compra: ${mensagemErro(consulta.error)}`}
            aoTentarDeNovo={() => consulta.refetch()}
          />
        )}
        {resposta && (
          <DetalhesDaResposta
            resposta={resposta}
            comparada={comparada}
            hoje={hoje}
            aoComparar={setComparada}
          />
        )}
      </div>
    </>
  );
}

function Esqueleto() {
  return (
    <>
      <span className="sr-only">Avaliando a compra…</span>
      <div aria-hidden="true" className="space-y-5">
        <Skeleton className="h-36 rounded-card" />
        <div className={GRADE_DA_COMPRA}>
          <Skeleton className="h-96 rounded-card" />
          <Skeleton className="h-96 rounded-card" />
        </div>
      </div>
    </>
  );
}
