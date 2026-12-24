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
import { avisoDoLancamento } from '@/features/conta/lib/regrasConta';
import { destinoDeVolta, estadoDeVolta } from '@/lib/voltarPara';
import { COLUNA_CENTRAL } from '@/lib/estilos';
import { useAplicar } from '@/hooks/useMovimentacoes';
import { useInvestimentos } from '@/hooks/useInvestimentos';
import { oQueLancarDoEstado, type OQueLancar } from '@/lib/oQueLancar';
import { useAviso } from '@/hooks/useAviso';
import { useMes } from '@/hooks/useMes';
import { mesDaData } from '@/lib/datas';
import { mensagemErro } from '@/lib/errosApi';
import { limparErro } from '@/lib/limparErro';

const OPCOES: { valor: OQueLancar; rotulo: string }[] = [
  { valor: 'DESPESA', rotulo: 'Despesa' },
  { valor: 'RECEITA', rotulo: 'Receita' },
  { valor: 'TRANSFERENCIA', rotulo: 'Transferência' },
  { valor: 'INVESTIMENTO', rotulo: 'Investimento' },
  { valor: 'COMPRA_CARTAO', rotulo: 'Compra no cartão' },
];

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
  const aplicar = useAplicar();
  // Já busca aqui, e não só ao escolher Investimento: trocar entre ele e Transferência mantém o que foi digitado
  const investimentos = useInvestimentos();
  const estado = useLocation().state;
  // Quem saiu para criar uma conta ou um produto volta para o que estava lançando
  const [oQueLancar, setOQueLancar] = useState<OQueLancar>(
    () => oQueLancarDoEstado(estado) ?? 'DESPESA',
  );
  const investindo = oQueLancar === 'INVESTIMENTO';
  const estadoDaVolta = { ...estadoDeVolta('novoLancamento'), oQueLancar };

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
      {investindo && (
        <p className="text-sm text-texto-suave">
          O dinheiro sai da conta e entra no produto. Diminui o saldo disponível, mas não conta como
          despesa.
        </p>
      )}

      {oQueLancar === 'TRANSFERENCIA' && contas.length < 2 ? (
        <Vazio>
          <p>Para transferir, você precisa de pelo menos duas contas.</p>
          <LinkTexto to="/contas/nova" state={estadoDaVolta} className="mt-2 inline-block">
            Criar outra conta
          </LinkTexto>
        </Vazio>
      ) : investindo && investimentos.isPending ? (
        <Carregando texto="Carregando produtos…" />
      ) : investindo && investimentos.isError ? (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar os produtos: ${mensagemErro(investimentos.error)}`}
          aoTentarDeNovo={() => investimentos.refetch()}
        />
      ) : investindo && investimentos.data?.produtos.length === 0 ? (
        <Vazio>
          <p>Para investir, cadastre um produto.</p>
          <LinkTexto to="/investimentos/novo" state={estadoDaVolta} className="mt-2 inline-block">
            Cadastrar produto
          </LinkTexto>
        </Vazio>
      ) : oQueLancar === 'COMPRA_CARTAO' ? (
        <CompraNoCartao />
      ) : oQueLancar === 'DESPESA' || oQueLancar === 'RECEITA' ? (
        // Um formulário só para despesa e receita: trocar entre elas mantém o que foi digitado
        <FormularioLancamento
          key="lancamento"
          contas={contas}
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
          produtos={investindo ? investimentos.data?.produtos : undefined}
          enviando={transferir.isPending || aplicar.isPending}
          erro={investindo ? aplicar.error : transferir.error}
          textoBotao={investindo ? 'Investir' : 'Transferir'}
          textoEnviando={investindo ? 'Investindo…' : 'Transferindo…'}
          aoMudar={limparErro(transferir, aplicar)}
          aoEnviar={(valores, aoErro) => {
            if (!investindo) {
              transferir.mutate(valores, {
                onSuccess: () => concluir(valores.data, 'Transferência salva.'),
                onError: aoErro,
              });
              return;
            }
            aplicar.mutate(
              {
                produtoId: valores.contaDestinoId,
                contaId: valores.contaOrigemId,
                valor: valores.valor,
                data: valores.data,
                descricao: valores.descricao,
                incluidoNoSaldoDaConta: valores.incluidoNoSaldoDaOrigem,
              },
              {
                onSuccess: () => concluir(valores.data, 'Investimento salvo.'),
                onError: aoErro,
              },
            );
          }}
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
