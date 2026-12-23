import { useRef, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { Botao } from '@/components/ui/Botao';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import type { Conta } from '@/api/contas';
import { FormularioLancamento } from '@/features/conta/components/FormularioLancamento';
import { FormularioTransferencia } from '@/features/conta/components/FormularioTransferencia';
import { CampoSelecao } from '@/components/form/CampoSelecao';
import { GrupoOpcoes } from '@/components/form/GrupoOpcoes';
import { useCartoes } from '@/hooks/useCartoes';
import { opcoesDeCartao } from '@/lib/opcoesDeCartao';
import { useContas } from '@/hooks/useContas';
import { useCriarLancamento, useCriarTransferencia } from '@/features/conta/hooks/useContasEscrita';
import {
  avisoDaTransferencia,
  avisoDoLancamento,
  contaQueFalta,
  oQueLancarDoEstado,
  type ContaQueFalta,
  type OQueLancar,
} from '@/features/conta/lib/regrasConta';
import { destinoDeVolta, estadoDeVolta } from '@/lib/voltarPara';
import { COLUNA_CENTRAL } from '@/lib/estilos';
import { useAviso } from '@/hooks/useAviso';
import { useMes } from '@/hooks/useMes';
import { ehContaComum } from '@/lib/contaComum';
import { mesDaData } from '@/lib/datas';
import { mensagemErro } from '@/lib/errosApi';

const OPCOES: { valor: OQueLancar; rotulo: string }[] = [
  { valor: 'DESPESA', rotulo: 'Despesa' },
  { valor: 'RECEITA', rotulo: 'Receita' },
  { valor: 'TRANSFERENCIA', rotulo: 'Transferência' },
  { valor: 'INVESTIMENTO', rotulo: 'Investimento' },
  { valor: 'COMPRA_CARTAO', rotulo: 'Compra no cartão' },
];

const FALTA: Record<Exclude<ContaQueFalta, 'nenhuma'>, { texto: string; link: string }> = {
  segunda: {
    texto: 'Para transferir, você precisa de pelo menos duas contas.',
    link: 'Criar outra conta',
  },
  investimento: {
    texto: 'Para investir, você precisa de uma conta de investimento, para onde o dinheiro vai.',
    link: 'Criar conta de investimento',
  },
  comumParaLancar: {
    texto:
      'Para lançar receita ou despesa, você precisa de uma conta comum (corrente, poupança ou dinheiro).',
    link: 'Criar conta comum',
  },
  comum: {
    texto:
      'Para investir, você precisa de uma conta comum (corrente, poupança ou dinheiro), de onde o dinheiro sai.',
    link: 'Criar conta comum',
  },
};

/** Lançar sem entrar numa conta: a conta se escolhe no formulário. */
export function NovoLancamentoGeral() {
  // Quem veio da tela Lançamentos volta para ela, com os filtros que estavam ligados
  const voltarPara = destinoDeVolta(useLocation().state, '/lancamentos');
  const contas = useContas();

  return (
    <section className={COLUNA_CENTRAL}>
      <CabecalhoTela titulo="Novo lançamento" voltarPara={voltarPara} />

      {contas.isPending && <Carregando texto="Carregando contas…" />}
      {contas.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar as contas: ${mensagemErro(contas.error)}`}
          aoTentarDeNovo={() => contas.refetch()}
        />
      )}
      {contas.isSuccess &&
        (contas.data.length === 0 ? (
          <Vazio>
            <p>Você ainda não tem contas. Crie uma para começar a lançar.</p>
            <LinkTexto to="/contas/nova" className="mt-2 inline-block">
              Criar a primeira conta
            </LinkTexto>
          </Vazio>
        ) : (
          <Lancar contas={contas.data} voltarPara={voltarPara} />
        ))}
    </section>
  );
}

function Lancar({ contas, voltarPara }: { contas: Conta[]; voltarPara: string }) {
  const navigate = useNavigate();
  const avisar = useAviso();
  const { setMes } = useMes();
  const criar = useCriarLancamento();
  const transferir = useCriarTransferencia();
  const estado = useLocation().state;
  // Quem saiu para criar uma conta volta para o que estava lançando
  const [oQueLancar, setOQueLancar] = useState<OQueLancar>(
    () => oQueLancarDoEstado(estado) ?? 'DESPESA',
  );
  const falta = contaQueFalta(contas, oQueLancar);

  // Com um cartão só, a etapa de escolher o cartão não pergunta nada: o clique vai direto para a compra. Pelo teclado
  // não: as setas já marcam a opção de quem só está passando por ela. Quem navega é o clique, e não a opção marcada,
  // para o "Voltar" não cair na compra de novo. Se os cartões ainda não chegaram, aparece a etapa.
  const cartoes = useCartoes();
  const comPonteiro = useRef(false);
  function escolher(opcao: OQueLancar) {
    if (opcao === 'COMPRA_CARTAO' && comPonteiro.current && cartoes.data?.length === 1) {
      navigate(rotaNovaCompra(cartoes.data[0].id), { state: estadoDeVolta('novoLancamento') });
      return;
    }
    setOQueLancar(opcao);
  }

  // Volta já no mês da data lançada, para o lançamento aparecer na lista
  const concluir = (data: string, aviso: string) => {
    setMes(mesDaData(data));
    avisar(aviso);
    navigate(voltarPara);
  };

  return (
    <>
      <div
        onPointerDownCapture={() => (comPonteiro.current = true)}
        onKeyDownCapture={() => (comPonteiro.current = false)}
      >
        <GrupoOpcoes legenda="O que lançar" opcoes={OPCOES} valor={oQueLancar} aoMudar={escolher} />
      </div>
      {oQueLancar === 'INVESTIMENTO' && (
        <p className="text-sm text-texto-suave">
          O dinheiro sai de uma conta comum e entra numa conta de investimento. Diminui o saldo
          disponível, mas não conta como despesa.
        </p>
      )}

      {falta && falta !== 'nenhuma' ? (
        <Vazio>
          <p>{FALTA[falta].texto}</p>
          <LinkTexto
            to={falta === 'investimento' ? '/contas/nova?tipo=INVESTIMENTO' : '/contas/nova'}
            state={{ ...estadoDeVolta('novoLancamento'), oQueLancar }}
            className="mt-2 inline-block"
          >
            {FALTA[falta].link}
          </LinkTexto>
        </Vazio>
      ) : oQueLancar === 'COMPRA_CARTAO' ? (
        <CompraNoCartao />
      ) : oQueLancar === 'DESPESA' || oQueLancar === 'RECEITA' ? (
        // Um formulário só para despesa e receita: trocar entre elas mantém o que foi digitado
        <FormularioLancamento
          key="lancamento"
          contas={contas.filter(ehContaComum)}
          tipo={oQueLancar}
          enviando={criar.isPending}
          erro={criar.error}
          textoBotao="Salvar lançamento"
          aoEnviar={(valores, aoErro, contaId) =>
            criar.mutate(
              { contaId, ...valores },
              {
                onSuccess: () => concluir(valores.data, avisoDoLancamento(valores.tipo)),
                onError: aoErro,
              },
            )
          }
        />
      ) : (
        <FormularioTransferencia
          key="transferencia"
          contas={contas}
          modo={oQueLancar === 'INVESTIMENTO' ? 'investimento' : 'transferencia'}
          enviando={transferir.isPending}
          erro={transferir.error}
          textoBotao={oQueLancar === 'INVESTIMENTO' ? 'Investir' : 'Transferir'}
          textoEnviando={oQueLancar === 'INVESTIMENTO' ? 'Investindo…' : 'Transferindo…'}
          aoEnviar={(valores, aoErro) =>
            transferir.mutate(valores, {
              onSuccess: () => concluir(valores.data, avisoDaTransferencia(contas, valores)),
              onError: aoErro,
            })
          }
        />
      )}
    </>
  );
}

const rotaNovaCompra = (cartaoId: string) => `/cartoes/${cartaoId}/compras/nova`;

/**
 * A compra se lança na tela Nova compra do cartão: aqui só se escolhe o cartão. O formulário de compra é da feature
 * cartao, e uma feature não importa de outra (ADR 0020).
 */
function CompraNoCartao() {
  const navigate = useNavigate();
  const cartoes = useCartoes();
  // Com um cartão só, ele já vem escolhido
  const [escolhido, setEscolhido] = useState<string | null>(null);
  const cartaoId = escolhido ?? (cartoes.data?.length === 1 ? cartoes.data[0].id : '');

  if (cartoes.isPending) return <Carregando texto="Carregando cartões…" />;
  if (cartoes.isError) {
    return (
      <ErroAoCarregar
        mensagem={`Não foi possível carregar os cartões: ${mensagemErro(cartoes.error)}`}
        aoTentarDeNovo={() => cartoes.refetch()}
      />
    );
  }
  if (cartoes.data.length === 0) {
    return (
      <Vazio>
        <p>Você ainda não tem cartões.</p>
        <LinkTexto to="/cartoes/novo" className="mt-2 inline-block">
          Cadastre um cartão primeiro
        </LinkTexto>
      </Vazio>
    );
  }
  return (
    <form
      noValidate
      className="flex flex-col gap-4.5"
      onSubmit={(e) => {
        e.preventDefault();
        if (cartaoId) {
          navigate(rotaNovaCompra(cartaoId), { state: estadoDeVolta('novoLancamento') });
        }
      }}
    >
      <CampoSelecao
        rotulo="Cartão"
        opcoes={opcoesDeCartao(cartoes.data, null)}
        dica="Na próxima tela você informa o valor, a data e as parcelas, e vê em que fatura a compra cai."
        value={cartaoId}
        onChange={(e) => setEscolhido(e.target.value)}
      />
      <Botao type="submit" disabled={!cartaoId}>
        Continuar
      </Botao>
    </form>
  );
}
