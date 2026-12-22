import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CONTAS } from '@/api/rotas';
import { backendContas, porMetodo } from '@/features/conta/test/backendContas';
import { contaFalsa } from '@/features/conta/test/dadosFalsos';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

describe('Contas', () => {
  it('lista as contas com o saldo de cada uma e o saldo disponível sem investimento', async () => {
    backendContas({
      contas: [
        contaFalsa({ id: 'c-1', nome: 'Nubank', saldoAtual: '4100.10' }),
        contaFalsa({ id: 'c-2', nome: 'Carteira', tipo: 'DINHEIRO', saldoAtual: '0.20' }),
        contaFalsa({
          id: 'c-3',
          nome: 'Reserva',
          tipo: 'INVESTIMENTO',
          produto: 'CDB',
          saldoAtual: '10000.00',
        }),
      ],
    });
    renderComApp(<App />, { rota: '/contas' });

    expect(await screen.findByText('Nubank')).toBeInTheDocument();
    expect(screen.getByTestId('saldo-disponivel')).toHaveTextContent('R$ 4.100,30');
    const reserva = screen.getByRole('link', { name: /Reserva/ });
    expect(reserva).toHaveTextContent('Investimento · CDB');
    expect(reserva).toHaveTextContent('R$ 10.000,00');
    expect(reserva).toHaveAttribute('href', '/contas/c-3');
  });

  it('mostra o estado vazio com o atalho para criar a primeira conta', async () => {
    backendContas();
    renderComApp(<App />, { rota: '/contas' });

    expect(await screen.findByText('Você ainda não tem contas.')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Criar a primeira conta' })).toHaveAttribute(
      'href',
      '/contas/nova',
    );
  });

  it('mostra erro com "Tentar de novo" quando a lista não carrega', async () => {
    backendContas({ extras: { [ROTAS_CONTAS.contas]: () => erroJson(500, 'Erro interno') } });
    renderComApp(<App />, { rota: '/contas' });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível carregar as contas',
    );
    expect(screen.getByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });
});

describe('NovaConta', () => {
  it('cria a conta com uma pergunta só sobre dinheiro e abre o extrato dela', async () => {
    const criada = contaFalsa({ id: 'c-9', nome: 'Inter', saldoAtual: '4100.00' });
    let contas = [] as ReturnType<typeof contaFalsa>[];
    const { corpos } = backendContas({
      extras: {
        [ROTAS_CONTAS.contas]: porMetodo({
          GET: () => Response.json(contas),
          POST: () => {
            contas = [criada];
            return Response.json(criada, { status: 201 });
          },
        }),
      },
    });
    renderComApp(<App />, { rota: '/contas/nova' });

    await userEvent.type(await screen.findByLabelText('Nome da conta'), 'Inter');
    await userEvent.type(screen.getByLabelText('Quanto tem nessa conta hoje?'), '4.100,00');
    await userEvent.click(screen.getByRole('button', { name: 'Criar conta' }));

    expect(await screen.findByRole('heading', { name: 'Inter' })).toBeInTheDocument();
    expect(screen.getAllByText('Conta Inter criada.')).toHaveLength(1);
    expect(corpos[ROTAS_CONTAS.contas]).toEqual({
      nome: 'Inter',
      tipo: 'CORRENTE',
      instituicao: null,
      produto: null,
      saldoDeHoje: '4100.00',
    });
  });

  it('pede o produto só para investimento', async () => {
    backendContas();
    renderComApp(<App />, { rota: '/contas/nova' });

    expect(await screen.findByLabelText('Nome da conta')).toBeInTheDocument();
    expect(screen.queryByLabelText('Produto')).not.toBeInTheDocument();

    await userEvent.selectOptions(screen.getByLabelText('Tipo'), 'INVESTIMENTO');
    await userEvent.type(screen.getByLabelText('Nome da conta'), 'Reserva');
    await userEvent.type(screen.getByLabelText('Quanto tem nessa conta hoje?'), '100');
    await userEvent.click(screen.getByRole('button', { name: 'Criar conta' }));

    expect(await screen.findByText(/Informe o produto do investimento/)).toBeInTheDocument();
  });

  it('saldo em branco é zero, sem erro', async () => {
    const criada = contaFalsa({ id: 'c-9', nome: 'Carteira', saldoAtual: '0.00' });
    const { corpos } = backendContas({
      extras: {
        [ROTAS_CONTAS.contas]: porMetodo({
          GET: () => Response.json([criada]),
          POST: () => Response.json(criada, { status: 201 }),
        }),
      },
    });
    renderComApp(<App />, { rota: '/contas/nova' });

    await userEvent.type(await screen.findByLabelText('Nome da conta'), 'Carteira');
    await userEvent.click(screen.getByRole('button', { name: 'Criar conta' }));

    expect(await screen.findByRole('heading', { name: 'Carteira' })).toBeInTheDocument();
    expect(corpos[ROTAS_CONTAS.contas]).toMatchObject({ saldoDeHoje: '0.00' });
  });

  it('o tipo vem da URL, e um tipo desconhecido é ignorado', async () => {
    backendContas();
    const { unmount } = renderComApp(<App />, { rota: '/contas/nova?tipo=INVESTIMENTO' });
    expect(await screen.findByLabelText('Tipo')).toHaveValue('INVESTIMENTO');
    expect(screen.getByLabelText('Produto')).toBeInTheDocument();
    unmount();

    renderComApp(<App />, { rota: '/contas/nova?tipo=QUALQUER' });
    expect(await screen.findByLabelText('Tipo')).toHaveValue('CORRENTE');
  });

  it('valida o valor antes de enviar', async () => {
    const { fetchMock } = backendContas();
    renderComApp(<App />, { rota: '/contas/nova' });

    await userEvent.type(await screen.findByLabelText('Nome da conta'), 'Inter');
    await userEvent.type(screen.getByLabelText('Quanto tem nessa conta hoje?'), 'muito');
    await userEvent.click(screen.getByRole('button', { name: 'Criar conta' }));

    const campo = screen.getByLabelText('Quanto tem nessa conta hoje?');
    expect(campo).toHaveAttribute('aria-invalid', 'true');
    expect(within(campo.parentElement!).getByText('Informe um valor como 4.100,00.')).toBeVisible();
    expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'POST')).toBe(false);
  });
});
