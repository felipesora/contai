import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useNavigate } from 'react-router-dom';
import App from '@/App';
import { ROTAS_CARTOES, ROTAS_CONTAS, ROTAS_INVESTIMENTOS, ROTAS_LANCAMENTOS } from '@/api/rotas';
import { cartaoFalso } from '@/features/cartao/test/backendCartoes';
import type { Conta } from '@/api/contas';
import type { Investimento } from '@/api/investimentos';
import { backendContas, porMetodo } from '@/features/conta/test/backendContas';
import { contaFalsa, itemDoMesFalso, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import { AVISO_LANCAMENTO_ANTERIOR } from '@/lib/referenciaDaConta';
import { hojeIso } from '@/lib/datas';
import { mesAtual } from '@/lib/mes';
import { produtoFalso, TOTAL } from '@/features/investimento/test/backendInvestimentos';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const hoje = hojeIso();
const mes = mesAtual();
// A Nubank foi criada hoje; as outras, em 2020
const nubank = contaFalsa({ id: 'c-1', nome: 'Nubank', dataReferencia: hoje });
const inter = contaFalsa({ id: 'c-2', nome: 'Inter', dataReferencia: '2020-01-01' });
const cdb = produtoFalso({ id: 'p-1', nome: 'CDB' });
const lci = produtoFalso({ id: 'p-2', nome: 'LCI' });
const categorias = [
  { id: 'cat-m', nome: 'Mercado', tipo: 'DESPESA' as const, arquivada: false },
  { id: 'cat-s', nome: 'Salário', tipo: 'RECEITA' as const, arquivada: false },
];

function backend(contas: Conta[] = [nubank, inter], produtos: Investimento[] = [cdb]) {
  return backendContas({
    contas,
    categorias,
    doMes: {
      [mes]: [],
      '2020-01': [itemDoMesFalso({ descricao: 'Lançado em 2020', data: '2020-01-10' })],
    },
    extras: {
      [ROTAS_INVESTIMENTOS.investimentos]: () => Response.json({ total: TOTAL, produtos }),
      [ROTAS_INVESTIMENTOS.aplicacoes('p-1')]: () => Response.json({}, { status: 201 }),
      [ROTAS_LANCAMENTOS.lancamentos]: porMetodo({
        POST: () => Response.json(lancamentoFalso(), { status: 201 }),
      }),
      [ROTAS_LANCAMENTOS.transferencias]: porMetodo({
        POST: () =>
          Response.json(
            { transferenciaId: 't-1', saida: lancamentoFalso(), entrada: lancamentoFalso() },
            { status: 201 },
          ),
      }),
    },
  });
}

async function abrir() {
  renderComApp(<App />, { rota: '/lancamentos/novo' });
  return screen.findByRole('group', { name: 'O que lançar' });
}

const escolher = (rotulo: string) => userEvent.click(screen.getByRole('radio', { name: rotulo }));
const opcoes = (rotulo: string) =>
  within(screen.getByLabelText(rotulo))
    .getAllByRole('option')
    .map((o) => o.textContent);
const mudarData = (data: string) =>
  fireEvent.change(screen.getByLabelText('Data'), { target: { value: data } });
const posts = (fetchMock: ReturnType<typeof backend>['fetchMock']) =>
  fetchMock.mock.calls.filter(([, init]) => init?.method === 'POST');

describe('NovoLancamentoGeral', () => {
  it('o botão da tela Lançamentos abre a tela, e o Voltar leva os filtros', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos?tipo=DESPESA' });

    const tela = within(await screen.findByRole('main'));
    await userEvent.click(await tela.findByRole('link', { name: 'Novo lançamento' }));
    expect(await screen.findByRole('heading', { name: 'Novo lançamento' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: '← Voltar' })).toHaveAttribute(
      'href',
      '/lancamentos?tipo=DESPESA',
    );
  });

  it('cria despesa na conta escolhida e volta para Lançamentos', async () => {
    const { corpos } = backend();
    await abrir();
    expect(screen.getByRole('radio', { name: 'Despesa' })).toBeChecked();

    await userEvent.selectOptions(screen.getByLabelText('Conta'), 'Inter');
    await userEvent.type(screen.getByLabelText('Valor'), '120,50');
    await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'Mercado');
    await userEvent.type(screen.getByLabelText('Descrição (opcional)'), 'Feira');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    expect(await screen.findByRole('heading', { name: 'Lançamentos' })).toBeInTheDocument();
    expect(screen.getAllByText('Despesa salva.')).toHaveLength(1);
    expect(corpos[ROTAS_LANCAMENTOS.lancamentos]).toEqual({
      contaId: 'c-2',
      tipo: 'DESPESA',
      valor: '-120.50',
      data: hoje,
      descricao: 'Feira',
      categoriaId: 'cat-m',
      incluidoNoSaldoInicial: false,
    });
  });

  it('cria receita com valor positivo', async () => {
    const { corpos } = backend();
    await abrir();
    await escolher('Receita');

    await userEvent.selectOptions(screen.getByLabelText('Conta'), 'Inter');
    await userEvent.type(screen.getByLabelText('Valor'), '4000');
    await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'Salário');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    await screen.findByRole('heading', { name: 'Lançamentos' });
    expect(screen.getAllByText('Receita salva.')).toHaveLength(1);
    expect(corpos[ROTAS_LANCAMENTOS.lancamentos]).toMatchObject({
      contaId: 'c-2',
      tipo: 'RECEITA',
      valor: '4000.00',
      categoriaId: 'cat-s',
    });
  });

  it('trocar despesa por receita limpa a categoria e mantém o que foi digitado', async () => {
    backend();
    await abrir();
    await userEvent.selectOptions(screen.getByLabelText('Conta'), 'Inter');
    await userEvent.type(screen.getByLabelText('Valor'), '50');
    await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'Mercado');

    await escolher('Receita');
    expect(screen.getByLabelText('Categoria')).toHaveValue('');
    expect(opcoes('Categoria')).toEqual(['Sem categoria', 'Salário']);
    expect(screen.getByLabelText('Valor')).toHaveValue('50');
    expect(screen.getByLabelText('Conta')).toHaveValue('c-2');
  });

  it('com mais de uma conta, nenhuma vem escolhida: salvar sem escolher mostra o erro no campo', async () => {
    const { fetchMock } = backend();
    await abrir();
    expect(screen.getByLabelText('Conta')).toHaveValue('');

    await userEvent.type(screen.getByLabelText('Valor'), '10');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    expect(await screen.findByText('Escolha a conta.')).toBeInTheDocument();
    expect(posts(fetchMock)).toHaveLength(0);
  });

  it('com uma conta só, ela já vem escolhida', async () => {
    backend([inter]);
    await abrir();
    expect(screen.getByLabelText('Conta')).toHaveValue('c-2');
    expect(opcoes('Conta')).toEqual(['Inter']);
  });

  it('o aviso de data segue a conta escolhida, e trocar a conta mantém os valores', async () => {
    backend();
    await abrir();
    await userEvent.type(screen.getByLabelText('Valor'), '75,00');
    mudarData('2021-05-01');
    // Sem conta escolhida, não há referência para comparar
    expect(screen.queryByRole('note')).not.toBeInTheDocument();

    await userEvent.selectOptions(screen.getByLabelText('Conta'), 'Nubank');
    expect(screen.getByRole('note')).toHaveTextContent(AVISO_LANCAMENTO_ANTERIOR);

    await userEvent.selectOptions(screen.getByLabelText('Conta'), 'Inter');
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
    expect(screen.getByLabelText('Valor')).toHaveValue('75,00');
    expect(screen.getByLabelText('Data')).toHaveValue('2021-05-01');
  });

  it('a pergunta "já estava no saldo?" usa a referência da conta escolhida', async () => {
    backend();
    await abrir();
    await userEvent.selectOptions(screen.getByLabelText('Conta'), 'Inter');
    expect(screen.queryByRole('group', { name: /já estava no saldo/ })).not.toBeInTheDocument();

    await userEvent.selectOptions(screen.getByLabelText('Conta'), 'Nubank');
    expect(screen.getByRole('group', { name: /já estava no saldo/ })).toBeInTheDocument();
  });

  it('investimento: sai de uma conta, vai para um produto, e envia como aplicação', async () => {
    const { corpos } = backend();
    await abrir();
    await escolher('Investimento');

    expect(opcoes('Sai de')).toEqual(['Escolha a conta', 'Nubank', 'Inter']);
    // Um produto só já vem escolhido
    expect(opcoes('Vai para')).toEqual(['CDB']);
    expect(screen.getByLabelText('Vai para')).toHaveValue('p-1');
    expect(screen.queryByLabelText('Categoria')).not.toBeInTheDocument();

    await userEvent.selectOptions(screen.getByLabelText('Sai de'), 'Nubank');
    await userEvent.type(screen.getByLabelText('Valor'), '100');
    // Só a Nubank tem o saldo informado hoje
    const pergunta = screen.getByRole('group', { name: /já tinha saído do saldo de Nubank/ });
    expect(screen.queryByRole('group', { name: /já tinha entrado/ })).not.toBeInTheDocument();
    await userEvent.click(within(pergunta).getByRole('radio', { name: 'Sim' }));
    await userEvent.click(screen.getByRole('button', { name: 'Investir' }));

    await screen.findByRole('heading', { name: 'Lançamentos' });
    expect(screen.getAllByText('Investimento salvo.')).toHaveLength(1);
    expect(corpos[ROTAS_INVESTIMENTOS.aplicacoes('p-1')]).toEqual({
      contaId: 'c-1',
      valor: '100.00',
      data: hoje,
      descricao: null,
      incluidoNoSaldoDaConta: true,
    });
  });

  it('trocar de transferência para investimento mantém o digitado, menos o destino', async () => {
    const { fetchMock } = backend(undefined, [cdb, lci]);
    await abrir();
    await escolher('Transferência');
    expect(opcoes('Vai para')).toEqual(['Escolha a conta', 'Nubank', 'Inter']);
    await userEvent.selectOptions(screen.getByLabelText('Sai de'), 'Nubank');
    await userEvent.selectOptions(screen.getByLabelText('Vai para'), 'Inter');
    await userEvent.type(screen.getByLabelText('Valor'), '30');

    await escolher('Investimento');
    expect(opcoes('Vai para')).toEqual(['Escolha o produto', 'CDB', 'LCI']);
    expect(screen.getByLabelText('Vai para')).toHaveValue('');
    expect(screen.getByLabelText('Sai de')).toHaveValue('c-1');
    expect(screen.getByLabelText('Valor')).toHaveValue('30');

    await userEvent.click(screen.getByRole('button', { name: 'Investir' }));
    expect(await screen.findByText('Escolha o produto.')).toBeInTheDocument();
    expect(posts(fetchMock)).toHaveLength(0);
  });

  it('a recusa da aplicação aparece no formulário', async () => {
    const recusa = 'Este produto foi cadastrado com a data de 01/12/2026.';
    backendContas({
      contas: [inter],
      extras: {
        [ROTAS_INVESTIMENTOS.investimentos]: () => Response.json({ total: TOTAL, produtos: [cdb] }),
        [ROTAS_INVESTIMENTOS.aplicacoes('p-1')]: () => erroJson(422, recusa),
      },
    });
    await abrir();
    await escolher('Investimento');
    await userEvent.type(await screen.findByLabelText('Valor'), '30');
    await userEvent.click(screen.getByRole('button', { name: 'Investir' }));
    expect(await screen.findByRole('alert')).toHaveTextContent(recusa);
    expect(screen.getByLabelText('Valor')).toHaveValue('30');

    await userEvent.type(screen.getByLabelText('Valor'), '0');
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('se os produtos não carregam, só o investimento mostra o erro', async () => {
    backendContas({
      contas: [inter],
      extras: { [ROTAS_INVESTIMENTOS.investimentos]: () => erroJson(500, 'Erro interno') },
    });
    await abrir();
    expect(screen.getByLabelText('Valor')).toBeInTheDocument();
    await escolher('Investimento');
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível carregar os produtos',
    );
    expect(screen.getByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });

  it('depois de salvar, Lançamentos abre no mês da data lançada', async () => {
    backend();
    await abrir();
    await userEvent.selectOptions(screen.getByLabelText('Conta'), 'Inter');
    await userEvent.type(screen.getByLabelText('Valor'), '10');
    mudarData('2020-01-10');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    expect(await screen.findByText('Lançado em 2020')).toBeInTheDocument();
  });

  describe('quando falta conta', () => {
    it('sem nenhuma conta ativa, mesmo com produtos, convida a criar a primeira', async () => {
      backend([]);
      renderComApp(<App />, { rota: '/lancamentos/novo' });

      expect(await screen.findByText(/Você ainda não tem contas/)).toBeInTheDocument();
      expect(screen.getByRole('link', { name: 'Criar a primeira conta' })).toHaveAttribute(
        'href',
        '/contas/nova',
      );
      expect(screen.queryByRole('group', { name: 'O que lançar' })).not.toBeInTheDocument();
    });

    it('transferência com uma conta só avisa que precisa de duas', async () => {
      backend([nubank]);
      await abrir();
      await escolher('Transferência');

      expect(
        screen.getByText('Para transferir, você precisa de pelo menos duas contas.'),
      ).toBeInTheDocument();
      expect(screen.queryByLabelText('Valor')).not.toBeInTheDocument();
    });

    it('investimento sem produto convida a cadastrar um', async () => {
      backend(undefined, []);
      await abrir();
      await escolher('Investimento');

      expect(await screen.findByText('Para investir, cadastre um produto.')).toBeInTheDocument();
      expect(screen.getByRole('link', { name: 'Cadastrar produto' })).toHaveAttribute(
        'href',
        '/investimentos/novo',
      );
      expect(screen.queryByLabelText('Valor')).not.toBeInTheDocument();
    });

    it('cadastra o produto e volta para o investimento, com ele já escolhido', async () => {
      let produtos: Investimento[] = [];
      backendContas({
        contas: [nubank, inter],
        extras: {
          [ROTAS_INVESTIMENTOS.investimentos]: porMetodo({
            GET: () => Response.json({ total: TOTAL, produtos }),
            POST: () => {
              produtos = [cdb];
              return Response.json({ ...cdb, historico: [] }, { status: 201 });
            },
          }),
        },
      });
      await abrir();
      await escolher('Investimento');
      await userEvent.click(await screen.findByRole('link', { name: 'Cadastrar produto' }));

      await userEvent.type(await screen.findByLabelText('Nome do produto'), 'CDB');
      expect(screen.getByRole('link', { name: '← Voltar' })).toHaveAttribute(
        'href',
        '/lancamentos/novo',
      );
      await userEvent.type(screen.getByLabelText('Tipo'), 'CDB');
      await userEvent.type(screen.getByLabelText('Quanto você aplicou até agora?'), '100');
      await userEvent.click(screen.getByRole('button', { name: 'Criar produto' }));

      expect(await screen.findByRole('heading', { name: 'Novo lançamento' })).toBeInTheDocument();
      expect(await screen.findByRole('radio', { name: 'Investimento' })).toBeChecked();
      expect(await screen.findByLabelText('Vai para')).toHaveValue('p-1');
    });
  });

  it('mostra erro ao carregar as contas', async () => {
    backendContas({ extras: { [ROTAS_CONTAS.contas]: () => erroJson(500, 'Erro interno') } });
    renderComApp(<App />, { rota: '/lancamentos/novo' });

    await waitFor(() =>
      expect(screen.getByRole('alert')).toHaveTextContent('Não foi possível carregar as contas'),
    );
  });
});

describe('NovoLancamentoGeral: compra no cartão', () => {
  const abrir = () => renderComApp(<App />, { rota: '/lancamentos/novo' });
  const comCartoes = (cartoes: ReturnType<typeof cartaoFalso>[]) =>
    backendContas({
      contas: [nubank],
      categorias,
      extras: { [ROTAS_CARTOES.cartoes]: () => Response.json(cartoes) },
    });

  it('escolhe o cartão e continua na Nova compra, que volta para o Novo lançamento', async () => {
    comCartoes([cartaoFalso(), cartaoFalso({ id: 'k-2', nome: 'Itaú' })]);
    abrir();

    await userEvent.click(await screen.findByRole('radio', { name: 'Compra no cartão' }));
    const continuar = await screen.findByRole('button', { name: 'Continuar' });
    // Com mais de um cartão, nenhum vem escolhido
    expect(continuar).toBeDisabled();

    await userEvent.selectOptions(screen.getByLabelText('Cartão'), 'k-2');
    await userEvent.click(continuar);

    expect(await screen.findByRole('heading', { name: 'Nova compra' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: '← Voltar' })).toHaveAttribute(
      'href',
      '/lancamentos/novo',
    );
  });

  const opcao = (nome: string) => screen.getByRole('radio', { name: nome });

  /** Espera os cartões chegarem: antes disso, o clique mostra a etapa. */
  const cartoesChegaram = (fetchMock: ReturnType<typeof comCartoes>['fetchMock']) =>
    waitFor(async () => {
      const i = fetchMock.mock.calls.findIndex(([url]) => url === ROTAS_CARTOES.cartoes);
      expect(i).toBeGreaterThanOrEqual(0);
      await fetchMock.mock.results[i].value;
    });

  it('com um cartão só, o clique abre a compra, e "Voltar" mostra outro tipo, sem laço', async () => {
    const { fetchMock } = comCartoes([cartaoFalso()]);
    abrir();
    await screen.findByRole('group', { name: 'O que lançar' });
    await cartoesChegaram(fetchMock);

    await userEvent.click(opcao('Compra no cartão'));
    expect(await screen.findByRole('heading', { name: 'Nova compra' })).toBeInTheDocument();

    await userEvent.click(screen.getByRole('link', { name: '← Voltar' }));
    expect(await screen.findByRole('heading', { name: 'Novo lançamento' })).toBeInTheDocument();
    expect(opcao('Despesa')).toBeChecked();
    expect(screen.getByLabelText('Valor')).toBeInTheDocument();
  });

  it('o voltar do navegador também não cai na compra de novo', async () => {
    function VoltarDoNavegador() {
      const navigate = useNavigate();
      return <button onClick={() => navigate(-1)}>voltar do navegador</button>;
    }
    const { fetchMock } = comCartoes([cartaoFalso()]);
    renderComApp(
      <>
        <App />
        <VoltarDoNavegador />
      </>,
      { rota: '/lancamentos/novo' },
    );
    await screen.findByRole('group', { name: 'O que lançar' });
    await cartoesChegaram(fetchMock);
    await userEvent.click(opcao('Compra no cartão'));
    await screen.findByRole('heading', { name: 'Nova compra' });

    await userEvent.click(screen.getByRole('button', { name: 'voltar do navegador' }));
    expect(await screen.findByRole('heading', { name: 'Novo lançamento' })).toBeInTheDocument();
    expect(opcao('Despesa')).toBeChecked();
  });

  it('com um cartão só, passar pelas opções com as setas não troca de tela', async () => {
    const { fetchMock } = comCartoes([cartaoFalso()]);
    abrir();
    await screen.findByRole('group', { name: 'O que lançar' });
    await cartoesChegaram(fetchMock);

    // Mesmo depois de um clique, a seta conta como teclado
    await userEvent.click(opcao('Investimento'));
    await userEvent.keyboard('{ArrowRight}');
    expect(opcao('Compra no cartão')).toBeChecked();
    expect(screen.getByRole('heading', { name: 'Novo lançamento' })).toBeInTheDocument();
    expect(await screen.findByLabelText('Cartão')).toHaveValue('k-1');

    await userEvent.click(screen.getByRole('button', { name: 'Continuar' }));
    expect(await screen.findByRole('heading', { name: 'Nova compra' })).toBeInTheDocument();
  });

  it('sem cartão, pede para cadastrar um primeiro', async () => {
    comCartoes([]);
    abrir();

    await userEvent.click(await screen.findByRole('radio', { name: 'Compra no cartão' }));
    expect(
      await screen.findByRole('link', { name: 'Cadastre um cartão primeiro' }),
    ).toHaveAttribute('href', '/cartoes/novo');
  });
});

describe('NovoLancamentoGeral: aviso de saldo', () => {
  it('investimento maior que o saldo avisa, e ainda dá para investir', async () => {
    backend([{ ...inter, saldoAtual: '1500.00' }]);
    await abrir();
    await escolher('Investimento');
    await userEvent.type(screen.getByLabelText('Valor'), '2000');

    expect(screen.getByRole('note')).toHaveTextContent(
      /A conta Inter tem R\$\s1\.500,00\. Depois disso, ela fica com -R\$\s500,00\./,
    );
    expect(screen.getByRole('button', { name: 'Investir' })).toBeEnabled();
  });

  it('despesa: só avisa depois de escolher a conta', async () => {
    backend();
    await abrir();
    await userEvent.type(screen.getByLabelText('Valor'), '5000');
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
    await userEvent.selectOptions(screen.getByLabelText('Conta'), 'Inter');
    expect(screen.getByRole('note')).toHaveTextContent(/A conta Inter tem/);
  });
});
