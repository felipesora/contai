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
  it('lista as contas com o saldo de cada uma e diz onde ficam os investimentos', async () => {
    backendContas({
      contas: [
        contaFalsa({ id: 'c-1', nome: 'Nubank', saldoAtual: '4100.10' }),
        contaFalsa({ id: 'c-2', nome: 'Carteira', tipo: 'DINHEIRO', saldoAtual: '0.20' }),
      ],
    });
    renderComApp(<App />, { rota: '/contas' });

    expect(await screen.findByText('Nubank')).toBeInTheDocument();
    expect(screen.getByTestId('saldo-disponivel')).toHaveTextContent('R$ 4.100,30');
    const tela = within(screen.getByRole('main'));
    expect(tela.getByText(/Investimentos ficam na/)).toBeInTheDocument();
    expect(tela.getByRole('link', { name: 'tela deles' })).toHaveAttribute(
      'href',
      '/investimentos',
    );
    expect(tela.getByRole('link', { name: /^Nubank/ })).toHaveAttribute('href', '/contas/c-1');
  });

  it('mostra o estado vazio com o atalho para criar a primeira conta', async () => {
    backendContas();
    renderComApp(<App />, { rota: '/contas' });

    expect(await screen.findByText('Você ainda não tem contas.')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Criar a primeira conta' })).toHaveAttribute(
      'href',
      '/contas/nova',
    );
    // Quem só tem produtos também cai aqui
    expect(screen.getByRole('link', { name: 'tela deles' })).toHaveAttribute(
      'href',
      '/investimentos',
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
      saldoDeHoje: '4100.00',
    });
  });

  it('não oferece investimento, nem pelo endereço antigo', async () => {
    backendContas();
    renderComApp(<App />, { rota: '/contas/nova?tipo=INVESTIMENTO' });

    const tipo = await screen.findByLabelText('Tipo');
    expect(tipo).toHaveValue('CORRENTE');
    expect(within(tipo).queryByRole('option', { name: 'Investimento' })).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Produto')).not.toBeInTheDocument();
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
