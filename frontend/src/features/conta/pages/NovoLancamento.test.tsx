import { fireEvent, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CATEGORIAS, ROTAS_LANCAMENTOS } from '@/api/rotas';
import { backendContas, porMetodo, urlExtrato } from '@/features/conta/test/backendContas';
import { contaFalsa, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import { DATA_FUTURA_DO_LANCAMENTO } from '@/lib/esquemasDeCampo';
import { AVISO_LANCAMENTO_ANTERIOR, perguntaMesmoDia } from '@/lib/referenciaDaConta';
import { hojeIso, mesDaData } from '@/lib/datas';
import { mesAtual } from '@/lib/mes';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const hoje = hojeIso();
const PERGUNTA_MESMO_DIA = /já estava no saldo/;
// A conta foi criada hoje: a data de referência é hoje.
const nubank = contaFalsa({ id: 'c-1', nome: 'Nubank', dataReferencia: hoje });

function backend(extras = {}, conta = nubank) {
  return backendContas({
    contas: [conta],
    extratos: {
      [urlExtrato('c-1', mesAtual())]: [],
      [urlExtrato('c-1', '2020-01')]: [],
    },
    extras: {
      [ROTAS_LANCAMENTOS.lancamentos]: porMetodo({
        POST: () => Response.json(lancamentoFalso(), { status: 201 }),
      }),
      ...extras,
    },
  });
}

async function abrir() {
  renderComApp(<App />, { rota: '/contas/c-1/lancamentos/novo' });
  return screen.findByLabelText('Valor');
}

const mudarData = (data: string) =>
  fireEvent.change(screen.getByLabelText('Data'), { target: { value: data } });

describe('NovoLancamento', () => {
  it('lança despesa com valor negativo, na data de hoje, e volta para o extrato', async () => {
    const { corpos } = backend();
    await userEvent.type(await abrir(), '120,50');
    await userEvent.type(screen.getByLabelText('Descrição (opcional)'), 'Luz');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    expect(await screen.findByRole('heading', { name: 'Nubank' })).toBeInTheDocument();
    expect(screen.getAllByText('Despesa salva.')).toHaveLength(1);
    expect(corpos[ROTAS_LANCAMENTOS.lancamentos]).toEqual({
      contaId: 'c-1',
      tipo: 'DESPESA',
      valor: '-120.50',
      data: hoje,
      descricao: 'Luz',
      categoriaId: null,
      incluidoNoSaldoInicial: false,
    });
  });

  it('receita vai positiva', async () => {
    const { corpos } = backend();
    await abrir();
    await userEvent.click(screen.getByLabelText('Receita'));
    await userEvent.type(screen.getByLabelText('Valor'), '4000');
    mudarData('2020-01-05');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    await screen.findByRole('heading', { name: 'Nubank' });
    expect(screen.getAllByText('Receita salva.')).toHaveLength(1);
    expect(corpos[ROTAS_LANCAMENTOS.lancamentos]).toMatchObject({
      tipo: 'RECEITA',
      valor: '4000.00',
      data: '2020-01-05',
    });
  });

  it('data anterior à de referência mostra o aviso de que não muda o saldo atual', async () => {
    backend();
    await abrir();
    expect(screen.queryByText(AVISO_LANCAMENTO_ANTERIOR)).not.toBeInTheDocument();

    mudarData('2020-01-05');

    expect(await screen.findByRole('note')).toHaveTextContent(AVISO_LANCAMENTO_ANTERIOR);
    expect(screen.queryByRole('group', { name: PERGUNTA_MESMO_DIA })).not.toBeInTheDocument();
  });

  it('no mesmo dia da referência pergunta se já estava no saldo, com "Não" marcado', async () => {
    const { corpos } = backend();
    await abrir();

    const pergunta = screen.getByRole('group', { name: perguntaMesmoDia(hoje) });
    expect(screen.getByRole('radio', { name: 'Não' })).toBeChecked();

    await userEvent.click(screen.getByRole('radio', { name: 'Sim' }));
    await userEvent.type(screen.getByLabelText('Valor'), '50');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    await screen.findByRole('heading', { name: 'Nubank' });
    expect(pergunta).not.toBeInTheDocument();
    expect(corpos[ROTAS_LANCAMENTOS.lancamentos]).toMatchObject({
      data: hoje,
      incluidoNoSaldoInicial: true,
    });
  });

  it('depois da data de referência não avisa nem pergunta nada', async () => {
    // Data futura é recusada: o "depois" é hoje numa conta informada no passado
    backend({}, contaFalsa({ id: 'c-1', nome: 'Nubank', dataReferencia: '2020-01-01' }));
    await abrir();
    expect(screen.getByLabelText('Data')).toHaveValue(hoje);

    expect(screen.queryByRole('note')).not.toBeInTheDocument();
    expect(screen.queryByRole('group', { name: PERGUNTA_MESMO_DIA })).not.toBeInTheDocument();
  });

  it('o campo de data não oferece dia depois de hoje', async () => {
    backend();
    await abrir();

    expect(screen.getByLabelText('Data')).toHaveAttribute('max', hoje);
  });

  it('data depois de hoje mostra o erro e não envia', async () => {
    const { corpos } = backend();
    await userEvent.type(await abrir(), '10');
    mudarData('2999-01-01');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    expect(await screen.findByText(DATA_FUTURA_DO_LANCAMENTO)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Cadastrar recorrência' })).toHaveAttribute(
      'href',
      '/recorrencias/nova',
    );
    expect(screen.getByLabelText('Data')).toHaveAttribute('aria-invalid', 'true');
    expect(corpos[ROTAS_LANCAMENTOS.lancamentos]).toBeUndefined();
  });

  it('mostra embaixo do campo o erro de validação do backend', async () => {
    backend({
      [ROTAS_LANCAMENTOS.lancamentos]: porMetodo({
        POST: () =>
          erroJson(400, 'Há campos inválidos.', [
            { campo: 'valor', mensagem: 'Valor acima do limite.' },
          ]),
      }),
    });
    await userEvent.type(await abrir(), '10');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    expect(await screen.findByText('Valor acima do limite.')).toBeInTheDocument();
    expect(screen.getByLabelText('Valor')).toHaveAttribute('aria-invalid', 'true');
  });

  it('mostra a regra de negócio do backend no alerta geral', async () => {
    backend({
      [ROTAS_LANCAMENTOS.lancamentos]: porMetodo({
        POST: () => erroJson(422, 'A conta está arquivada.'),
      }),
    });
    await userEvent.type(await abrir(), '10');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('A conta está arquivada.');
  });

  it('o extrato abre no mês do lançamento', async () => {
    backend();
    await abrir();
    await userEvent.type(screen.getByLabelText('Valor'), '10');
    mudarData('2020-01-05');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    expect(await screen.findByText(/Extrato de janeiro de 2020/i)).toBeInTheDocument();
    expect(mesDaData('2020-01-05')).toBe('2020-01');
  });
});

describe('NovoLancamento: categoria', () => {
  const mercado = { id: 'cat-m', nome: 'Mercado', tipo: 'DESPESA' as const, arquivada: false };
  const lazer = { id: 'cat-l', nome: 'Lazer', tipo: 'DESPESA' as const, arquivada: false };
  const salario = { id: 'cat-s', nome: 'Salário', tipo: 'RECEITA' as const, arquivada: false };

  function backendComCategorias(extras = {}) {
    return backendContas({
      contas: [nubank],
      categorias: [lazer, mercado, salario],
      extratos: { [urlExtrato('c-1', mesAtual())]: [] },
      extras: {
        [ROTAS_LANCAMENTOS.lancamentos]: porMetodo({
          POST: () => Response.json(lancamentoFalso(), { status: 201 }),
        }),
        ...extras,
      },
    });
  }

  const opcoes = () =>
    within(screen.getByLabelText('Categoria'))
      .getAllByRole('option')
      .map((o) => o.textContent);

  it('começa em "Sem categoria" e mostra só as categorias do tipo escolhido', async () => {
    backendComCategorias();
    await abrir();

    await screen.findByRole('option', { name: 'Mercado' });
    expect(screen.getByLabelText('Categoria')).toHaveValue('');
    expect(opcoes()).toEqual(['Sem categoria', 'Lazer', 'Mercado']);
  });

  it('lança com a categoria escolhida', async () => {
    const { corpos } = backendComCategorias();
    await userEvent.type(await abrir(), '50');
    await userEvent.selectOptions(
      screen.getByLabelText('Categoria'),
      await screen.findByRole('option', { name: 'Mercado' }),
    );
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    await screen.findByRole('heading', { name: 'Nubank' });
    expect(corpos[ROTAS_LANCAMENTOS.lancamentos]).toMatchObject({
      tipo: 'DESPESA',
      valor: '-50.00',
      categoriaId: 'cat-m',
    });
  });

  it('sem escolher, envia categoriaId null', async () => {
    const { corpos } = backendComCategorias();
    await userEvent.type(await abrir(), '30');
    await screen.findByRole('option', { name: 'Mercado' });
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    await screen.findByRole('heading', { name: 'Nubank' });
    expect(corpos[ROTAS_LANCAMENTOS.lancamentos]).toMatchObject({ categoriaId: null });
  });

  it('trocar o tipo volta para "Sem categoria" e troca as opções', async () => {
    const { corpos } = backendComCategorias();
    await userEvent.type(await abrir(), '10');
    await userEvent.selectOptions(
      screen.getByLabelText('Categoria'),
      await screen.findByRole('option', { name: 'Mercado' }),
    );

    await userEvent.click(screen.getByLabelText('Receita'));

    expect(screen.getByLabelText('Categoria')).toHaveValue('');
    expect(opcoes()).toEqual(['Sem categoria', 'Salário']);
    mudarData('2020-01-05');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));
    await screen.findByRole('heading', { name: 'Nubank' });
    expect(corpos[ROTAS_LANCAMENTOS.lancamentos]).toMatchObject({
      tipo: 'RECEITA',
      categoriaId: null,
    });
  });

  it('se a lista de categorias falha, avisa e salva sem categoria', async () => {
    const { corpos } = backendComCategorias({
      [ROTAS_CATEGORIAS.categorias]: () => erroJson(500, 'Erro interno'),
    });
    await userEvent.type(await abrir(), '15');

    expect(await screen.findByText(/Não foi possível carregar as categorias/)).toBeInTheDocument();
    expect(opcoes()).toEqual(['Sem categoria']);
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    await screen.findByRole('heading', { name: 'Nubank' });
    expect(corpos[ROTAS_LANCAMENTOS.lancamentos]).toMatchObject({
      valor: '-15.00',
      categoriaId: null,
    });
  });
});

describe('NovoLancamento: aviso de saldo', () => {
  const AVISO = /A conta Nubank tem R\$\s4\.100,00\. Depois disso, ela fica com -R\$\s900,00\./;

  it('despesa maior que o saldo avisa, e ainda dá para salvar', async () => {
    const { corpos } = backend();
    await userEvent.type(await abrir(), '5000');
    expect(screen.getByRole('note')).toHaveTextContent(AVISO);

    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));
    await screen.findByRole('heading', { name: 'Nubank' });
    expect(corpos[ROTAS_LANCAMENTOS.lancamentos]).toMatchObject({ valor: '-5000.00' });
  });

  it('some enquanto salva: o saldo recarrega já com o lançamento, e ele contaria duas vezes', async () => {
    backend({
      [ROTAS_LANCAMENTOS.lancamentos]: porMetodo({ POST: () => new Promise<Response>(() => {}) }),
    });
    await userEvent.type(await abrir(), '5000');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar lançamento' }));

    expect(await screen.findByRole('button', { name: 'Salvando…' })).toBeDisabled();
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
  });

  it('some em receita e quando o valor já estava no saldo', async () => {
    backend();
    await userEvent.type(await abrir(), '5000');

    await userEvent.click(screen.getByRole('radio', { name: 'Sim' }));
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole('radio', { name: 'Não' }));
    expect(screen.getByRole('note')).toBeInTheDocument();
    await userEvent.click(screen.getByLabelText('Receita'));
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
  });

  it('com data anterior ao saldo informado, só diz que o saldo não muda', async () => {
    backend();
    await userEvent.type(await abrir(), '5000');
    mudarData('2020-01-05');
    expect(screen.getByRole('note')).toHaveTextContent(AVISO_LANCAMENTO_ANTERIOR);
  });

  it('pelo endereço, conta de investimento explica em vez de abrir o formulário', async () => {
    backend({}, { ...nubank, nome: 'CDB', tipo: 'INVESTIMENTO' });
    renderComApp(<App />, { rota: '/contas/c-1/lancamentos/novo' });

    expect(await screen.findByText(/A conta CDB é de investimento/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Voltar ao extrato' })).toHaveAttribute(
      'href',
      '/contas/c-1',
    );
    expect(screen.queryByLabelText('Valor')).not.toBeInTheDocument();
  });
});
