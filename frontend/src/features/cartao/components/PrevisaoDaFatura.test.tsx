import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import type { FaturaPrevista } from '@/api/faturasPrevistas';
import { ROTAS_PAINEL } from '@/api/rotas';
import { backendCartoes, cartaoFalso } from '@/features/cartao/test/backendCartoes';
import { backendFatura, faturaCompleta } from '@/features/cartao/test/backendFatura';
import type { Mes } from '@/lib/mes';
import { ocultarValores } from '@/lib/valoresOcultos';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => {
  act(() => ocultarValores(false));
  vi.restoreAllMocks();
});

const previstaFalsa = (dados: Partial<FaturaPrevista> = {}): FaturaPrevista => ({
  cartaoId: 'k-1',
  mesReferencia: '2027-01' as Mes,
  totalPrevisto: '-460.00',
  totalDasRecorrencias: '-110.00',
  quantidadeDeRecorrencias: 2,
  ...dados,
});

const rota = (resposta: () => Response | Promise<Response>) => ({
  [ROTAS_PAINEL.faturasPrevistas]: resposta,
});
const comPrevistas = (...previstas: FaturaPrevista[]) => rota(() => Response.json(previstas));

const abrir = (caminho: string) => renderComApp(<App />, { rota: caminho });
const lista = () => screen.findByRole('list', { name: 'Cartões' });

/** Espera a resposta chegar à tela, para o "não aparece" não passar só por ser cedo demais. */
async function respondida({ fetchMock }: Pick<ReturnType<typeof backendCartoes>, 'fetchMock'>) {
  await waitFor(() =>
    expect(fetchMock.mock.calls.map(([url]) => String(url))).toContain(
      ROTAS_PAINEL.faturasPrevistas,
    ),
  );
  await act(() => new Promise((resolver) => setTimeout(resolver, 20)));
}

describe('na lista de cartões', () => {
  it('mostra a previsão e quanto vem de recorrências, no cartão certo', async () => {
    backendCartoes({
      ativos: [cartaoFalso(), cartaoFalso({ id: 'k-2', nome: 'Itaú' })],
      extras: comPrevistas(
        previstaFalsa(),
        previstaFalsa({
          cartaoId: 'k-2',
          totalPrevisto: '-390.00',
          totalDasRecorrencias: '-40.00',
          quantidadeDeRecorrencias: 1,
        }),
      ),
    });
    abrir('/cartoes');

    await screen.findAllByText(/Prevista até fechar/);
    const [nubank, itau] = within(await lista()).getAllByRole('listitem');
    expect(nubank).toHaveTextContent(/Fatura atualR\$\s350,00/);
    expect(nubank).toHaveTextContent(/Prevista até fechar: R\$\s460,00/);
    expect(nubank).toHaveTextContent(
      /Inclui R\$\s110,00 de 2 recorrências ainda não confirmadas\./,
    );
    expect(nubank).toHaveTextContent('Compras novas não entram.');
    expect(itau).toHaveTextContent(/Prevista até fechar: R\$\s390,00/);
    expect(itau).toHaveTextContent(/Inclui R\$\s40,00 de 1 recorrência ainda não confirmada\./);
  });

  it('a favor da pessoa, diz que é crédito', async () => {
    backendCartoes({
      ativos: [cartaoFalso()],
      extras: comPrevistas(previstaFalsa({ totalPrevisto: '10.00' })),
    });
    abrir('/cartoes');

    expect(await screen.findByText(/R\$\s10,00 a seu favor/)).toBeInTheDocument();
  });

  it('sem recorrência pendente, não mostra a previsão', async () => {
    const backend = backendCartoes({
      ativos: [cartaoFalso()],
      extras: comPrevistas(
        previstaFalsa({ totalDasRecorrencias: '0.00', quantidadeDeRecorrencias: 0 }),
      ),
    });
    abrir('/cartoes');

    expect(await lista()).toHaveTextContent(/R\$\s350,00/);
    await respondida(backend);
    expect(screen.queryByText(/Prevista até fechar/)).not.toBeInTheDocument();
  });

  it.each([
    ['com erro', () => erroJson(500, 'Falhou')],
    ['carregando', () => new Promise<Response>(() => {})],
  ])('%s na previsão, o cartão aparece normalmente', async (_, resposta) => {
    const backend = backendCartoes({ ativos: [cartaoFalso()], extras: rota(resposta) });
    abrir('/cartoes');

    expect(await lista()).toHaveTextContent(/R\$\s350,00/);
    await respondida(backend);
    expect(screen.queryByText(/Prevista até fechar/)).not.toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('com os valores ocultos, nenhum valor aparece, nem que é crédito', async () => {
    backendCartoes({
      ativos: [cartaoFalso()],
      extras: comPrevistas(previstaFalsa({ totalPrevisto: '10.00' })),
    });
    abrir('/cartoes');
    await screen.findByText(/Prevista até fechar/);

    act(() => ocultarValores(true));

    const cartoes = await lista();
    expect(cartoes).toHaveTextContent('Prevista até fechar');
    expect(cartoes).not.toHaveTextContent(/R\$\s\d/);
    expect(cartoes).not.toHaveTextContent('a seu favor');
  });
});

describe('na tela da fatura', () => {
  it('só aparece na fatura atual', async () => {
    backendFatura({
      faturas: [faturaCompleta({ mesReferencia: '2026-12' as Mes }), faturaCompleta()],
      extras: comPrevistas(previstaFalsa()),
    });
    abrir('/cartoes/k-1');

    expect(await screen.findByText(/Prevista até fechar/)).toHaveTextContent(/R\$\s460,00/);
    expect(screen.getByTestId('total-da-fatura')).toHaveTextContent(/^R\$\s100,00$/);

    await userEvent.click(screen.getByRole('button', { name: 'Fatura anterior' }));
    await screen.findByRole('heading', { name: 'Fatura de dezembro de 2026' });
    await screen.findByTestId('total-da-fatura');
    expect(screen.queryByText(/Prevista até fechar/)).not.toBeInTheDocument();
  });

  it('com erro na previsão, a fatura aparece normalmente', async () => {
    const backend = backendFatura({ extras: rota(() => erroJson(500, 'Falhou')) });
    abrir('/cartoes/k-1');

    expect(await screen.findByTestId('total-da-fatura')).toHaveTextContent(/R\$\s100,00/);
    await respondida(backend);
    expect(screen.queryByText(/Prevista até fechar/)).not.toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('cartão arquivado não mostra nem busca a previsão', async () => {
    const { fetchMock } = backendFatura({
      cartao: cartaoFalso({ arquivado: true }),
      extras: comPrevistas(previstaFalsa()),
    });
    abrir('/cartoes/k-1');

    await screen.findByTestId('total-da-fatura');
    expect(screen.queryByText(/Prevista até fechar/)).not.toBeInTheDocument();
    expect(fetchMock.mock.calls.map(([url]) => String(url))).not.toContain(
      ROTAS_PAINEL.faturasPrevistas,
    );
  });
});
