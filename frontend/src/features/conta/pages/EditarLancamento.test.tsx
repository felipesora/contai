import { fireEvent, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CATEGORIAS, ROTAS_LANCAMENTOS } from '@/api/rotas';
import { backendContas, porMetodo, urlExtrato } from '@/features/conta/test/backendContas';
import { contaFalsa, itemDoMesFalso, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import { DATA_FUTURA_DO_LANCAMENTO } from '@/lib/esquemasDeCampo';
import { perguntaMesmoDia } from '@/lib/referenciaDaConta';
import { hojeIso } from '@/lib/datas';
import { mesAtual } from '@/lib/mes';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const hoje = hojeIso();
const mes = mesAtual();
const nubank = contaFalsa({ id: 'c-1', nome: 'Nubank', dataReferencia: '2020-01-01' });
const luz = lancamentoFalso({
  id: 'l-2',
  tipo: 'DESPESA',
  valor: '-120.50',
  data: hoje,
  descricao: 'Luz',
});

function backend({ conta = nubank, linhas = [luz], extratos = {} } = {}) {
  return backendContas({
    contas: [conta],
    extratos: { [urlExtrato('c-1', mes)]: linhas, ...extratos },
    extras: {
      [ROTAS_LANCAMENTOS.lancamento('l-2')]: porMetodo({
        PUT: () => Response.json(lancamentoFalso({ id: 'l-2' })),
      }),
    },
  });
}

const abrir = (rota = `/contas/c-1/lancamentos/l-2/editar?mes=${mes}`) => {
  renderComApp(<App />, { rota });
  return screen.findByLabelText('Valor');
};

describe('EditarLancamento', () => {
  it('abre com os dados do lançamento e o valor positivo, sem trocar o tipo', async () => {
    backend();
    expect(await abrir()).toHaveValue('120,50');
    expect(screen.getByLabelText('Data')).toHaveValue(hoje);
    expect(screen.getByLabelText('Descrição (opcional)')).toHaveValue('Luz');
    expect(screen.getByText('Despesa')).toBeInTheDocument();
    expect(screen.queryByRole('radio', { name: 'Receita' })).not.toBeInTheDocument();
  });

  it('envia o PUT mantendo o sinal da despesa e volta para o extrato', async () => {
    const { corpos } = backend();
    const valor = await abrir();
    await userEvent.clear(valor);
    await userEvent.type(valor, '99,90');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    expect(await screen.findByRole('heading', { name: 'Nubank' })).toBeInTheDocument();
    expect(corpos[ROTAS_LANCAMENTOS.lancamento('l-2')]).toEqual({
      valor: '-99.90',
      data: hoje,
      descricao: 'Luz',
      categoriaId: null,
      incluidoNoSaldoInicial: false,
    });
  });

  it('no dia da referência mantém a resposta "já estava no saldo"', async () => {
    const { corpos } = backend({
      conta: contaFalsa({ id: 'c-1', nome: 'Nubank', dataReferencia: hoje }),
      linhas: [{ ...luz, incluidoNoSaldoInicial: true }],
    });
    await abrir();

    expect(screen.getByRole('group', { name: perguntaMesmoDia(hoje) })).toBeInTheDocument();
    expect(screen.getByRole('radio', { name: 'Sim' })).toBeChecked();
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    await screen.findByRole('heading', { name: 'Nubank' });
    expect(corpos[ROTAS_LANCAMENTOS.lancamento('l-2')]).toMatchObject({
      incluidoNoSaldoInicial: true,
    });
  });

  it('mudou a data de mês: o extrato abre no mês novo', async () => {
    backend({ extratos: { [urlExtrato('c-1', '2020-03')]: [] } });
    await abrir();
    fireEvent.change(screen.getByLabelText('Data'), { target: { value: '2020-03-10' } });
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    expect(await screen.findByText(/Nenhum lançamento em março de 2020/)).toBeInTheDocument();
  });

  it('mantém a recusa de data depois de hoje', async () => {
    const { corpos } = backend();
    await abrir();
    expect(screen.getByLabelText('Data')).toHaveAttribute('max', hoje);
    fireEvent.change(screen.getByLabelText('Data'), { target: { value: '2999-01-01' } });
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    expect(await screen.findByText(DATA_FUTURA_DO_LANCAMENTO)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Cadastrar recorrência' })).toHaveAttribute(
      'href',
      '/recorrencias/nova',
    );
    expect(corpos[ROTAS_LANCAMENTOS.lancamento('l-2')]).toBeUndefined();
  });

  it('com o mês na URL, abrir o link direto (recarregar) acha o lançamento de outro mês', async () => {
    backend({
      linhas: [],
      extratos: { [urlExtrato('c-1', '2020-03')]: [{ ...luz, data: '2020-03-10' }] },
    });
    expect(await abrir('/contas/c-1/lancamentos/l-2/editar?mes=2020-03')).toHaveValue('120,50');
    expect(screen.getByLabelText('Data')).toHaveValue('2020-03-10');
  });

  it('lançamento que não está no extrato aparece como não encontrado', async () => {
    backend({ linhas: [] });
    renderComApp(<App />, { rota: `/contas/c-1/lancamentos/l-2/editar?mes=${mes}` });

    expect(await screen.findByText(/Lançamento não encontrado/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Voltar ao extrato' })).toHaveAttribute(
      'href',
      '/contas/c-1',
    );
  });

  it('o saldo inicial não se edita por aqui', async () => {
    backend({ linhas: [lancamentoFalso({ id: 'l-2', tipo: 'SALDO_INICIAL', data: hoje })] });
    renderComApp(<App />, { rota: `/contas/c-1/lancamentos/l-2/editar?mes=${mes}` });
    expect(await screen.findByText(/Lançamento não encontrado/)).toBeInTheDocument();
  });

  it('sem ?mes mostra não encontrado', async () => {
    backend();
    renderComApp(<App />, { rota: '/contas/c-1/lancamentos/l-2/editar' });
    expect(await screen.findByText(/Lançamento não encontrado/)).toBeInTheDocument();
  });
});

describe('EditarLancamento: categoria', () => {
  const mercado = { id: 'cat-m', nome: 'Mercado', tipo: 'DESPESA' as const, arquivada: false };
  const lazer = { id: 'cat-l', nome: 'Lazer', tipo: 'DESPESA' as const, arquivada: false };
  const salario = { id: 'cat-s', nome: 'Salário', tipo: 'RECEITA' as const, arquivada: false };

  function backendComCategoria(categoria: { id: string; nome: string }, extras = {}) {
    return backendContas({
      contas: [nubank],
      categorias: [lazer, mercado, salario],
      extratos: { [urlExtrato('c-1', mes)]: [{ ...luz, categoria }] },
      extras: {
        [ROTAS_LANCAMENTOS.lancamento('l-2')]: porMetodo({
          PUT: () => Response.json(lancamentoFalso({ id: 'l-2' })),
        }),
        ...extras,
      },
    });
  }

  const opcoes = () =>
    within(screen.getByLabelText('Categoria'))
      .getAllByRole('option')
      .map((o) => o.textContent);

  async function salvarValor(valor: string) {
    const campo = await abrir();
    await userEvent.clear(campo);
    await userEvent.type(campo, valor);
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));
    await screen.findByRole('heading', { name: 'Nubank' });
  }

  it('abre com a categoria atual e só as opções do tipo do lançamento', async () => {
    backendComCategoria({ id: 'cat-m', nome: 'Mercado' });
    await abrir();

    await screen.findByRole('option', { name: 'Lazer' });
    expect(screen.getByLabelText('Categoria')).toHaveValue('cat-m');
    expect(opcoes()).toEqual(['Sem categoria', 'Lazer', 'Mercado']);
  });

  it('editar só o valor mantém a categoria', async () => {
    const { corpos } = backendComCategoria({ id: 'cat-m', nome: 'Mercado' });
    await salvarValor('80');

    expect(corpos[ROTAS_LANCAMENTOS.lancamento('l-2')]).toMatchObject({
      valor: '-80.00',
      categoriaId: 'cat-m',
    });
  });

  it('categoria arquivada aparece com "(arquivada)" e é mantida', async () => {
    const { corpos } = backendComCategoria({ id: 'cat-a', nome: 'Academia' });
    await abrir();

    await screen.findByRole('option', { name: 'Academia (arquivada)' });
    expect(screen.getByLabelText('Categoria')).toHaveValue('cat-a');
    expect(opcoes()).toEqual(['Sem categoria', 'Academia (arquivada)', 'Lazer', 'Mercado']);

    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));
    await screen.findByRole('heading', { name: 'Nubank' });
    expect(corpos[ROTAS_LANCAMENTOS.lancamento('l-2')]).toMatchObject({ categoriaId: 'cat-a' });
  });

  it('tirar a categoria envia null', async () => {
    const { corpos } = backendComCategoria({ id: 'cat-m', nome: 'Mercado' });
    await abrir();
    await screen.findByRole('option', { name: 'Lazer' });

    await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'Sem categoria');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    await screen.findByRole('heading', { name: 'Nubank' });
    expect(corpos[ROTAS_LANCAMENTOS.lancamento('l-2')]).toMatchObject({ categoriaId: null });
  });

  it('se a lista de categorias falha, avisa e mantém a categoria atual', async () => {
    const { corpos } = backendComCategoria(
      { id: 'cat-m', nome: 'Mercado' },
      { [ROTAS_CATEGORIAS.categorias]: () => erroJson(500, 'Erro interno') },
    );
    await abrir();

    expect(await screen.findByText(/Não foi possível carregar as categorias/)).toBeInTheDocument();
    expect(screen.getByLabelText('Categoria')).toHaveValue('cat-m');
    expect(opcoes()).toEqual(['Sem categoria', 'Mercado']);

    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));
    await screen.findByRole('heading', { name: 'Nubank' });
    expect(corpos[ROTAS_LANCAMENTOS.lancamento('l-2')]).toMatchObject({ categoriaId: 'cat-m' });
  });

  it('abre com a categoria atual escolhida antes de a lista chegar', async () => {
    backendComCategoria(
      { id: 'cat-m', nome: 'Mercado' },
      { [ROTAS_CATEGORIAS.categorias]: () => new Promise<Response>(() => {}) },
    );
    await abrir();

    expect(screen.getByLabelText('Categoria')).toHaveValue('cat-m');
    expect(opcoes()).toEqual(['Sem categoria', 'Mercado']);
  });
});

describe('EditarLancamento aberto pela tela Lançamentos', () => {
  async function abrirPelaTelaLancamentos() {
    const { corpos } = backendContas({
      contas: [nubank],
      extratos: { [urlExtrato('c-1', mes)]: [luz] },
      doMes: {
        [mes]: [
          itemDoMesFalso({
            id: 'l-2',
            tipo: 'DESPESA',
            valor: '-120.50',
            data: hoje,
            descricao: 'Luz',
          }),
        ],
      },
      extras: {
        [ROTAS_LANCAMENTOS.lancamento('l-2')]: porMetodo({
          PUT: () => Response.json(lancamentoFalso({ id: 'l-2' })),
        }),
      },
    });
    renderComApp(<App />, { rota: '/lancamentos' });
    await userEvent.click(await screen.findByRole('link', { name: 'Editar Luz' }));
    await screen.findByLabelText('Valor');
    return corpos;
  }

  it('salvar volta para Lançamentos, não para o extrato', async () => {
    const corpos = await abrirPelaTelaLancamentos();
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    expect(await screen.findByRole('heading', { name: 'Lançamentos' })).toBeInTheDocument();
    expect(corpos[ROTAS_LANCAMENTOS.lancamento('l-2')]).toMatchObject({ valor: '-120.50' });
  });

  it('"Voltar" leva para Lançamentos', async () => {
    await abrirPelaTelaLancamentos();
    expect(screen.getByRole('link', { name: '← Voltar' })).toHaveAttribute('href', '/lancamentos');
  });
});

describe('EditarLancamento: aviso de saldo', () => {
  it('desconta o valor antigo, e só avisa se a mudança deixa a conta negativa', async () => {
    // Os 100,00 de saldo já contam a despesa de 120,50
    backend({ conta: { ...nubank, saldoAtual: '100.00' } });
    const valor = await abrir();
    expect(screen.queryByRole('note')).not.toBeInTheDocument();

    await userEvent.clear(valor);
    await userEvent.type(valor, '220,50');
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
    await userEvent.clear(valor);
    await userEvent.type(valor, '230,50');
    expect(screen.getByRole('note')).toHaveTextContent(
      /Com essa mudança, a conta Nubank fica com -R\$\s10,00\./,
    );
  });

  it('pelo endereço, lançamento antigo em investimento explica em vez de abrir o formulário', async () => {
    backend({ conta: { ...nubank, nome: 'CDB', tipo: 'INVESTIMENTO' } });
    renderComApp(<App />, { rota: `/contas/c-1/lancamentos/l-2/editar?mes=${mes}` });

    expect(await screen.findByText(/A conta CDB é de investimento/)).toBeInTheDocument();
    expect(screen.queryByLabelText('Valor')).not.toBeInTheDocument();
  });
});
