import { fireEvent, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_LANCAMENTOS } from '@/api/rotas';
import { backendContas, porMetodo, urlExtrato } from '@/features/conta/test/backendContas';
import { contaFalsa, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import { DATA_FUTURA } from '@/features/conta/lib/esquemasConta';
import { perguntaMesmoDia } from '@/features/conta/lib/regrasConta';
import { hojeIso } from '@/lib/datas';
import { mesAtual } from '@/lib/mes';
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

    expect(await screen.findByText(DATA_FUTURA)).toBeInTheDocument();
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
