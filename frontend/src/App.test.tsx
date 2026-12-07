import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from './App';
import { renderComApp } from '@/test/renderComApp';

function mockFetch(resposta: () => Promise<Response>) {
  vi.spyOn(globalThis, 'fetch').mockImplementation(resposta);
}

afterEach(() => vi.restoreAllMocks());

describe('App', () => {
  it('mostra "API ok" quando o health responde UP', async () => {
    mockFetch(async () => Response.json({ status: 'UP' }));
    renderComApp(<App />);

    expect(screen.getByText('Verificando API…')).toBeInTheDocument();
    expect(await screen.findByText('API ok ✅ (v2)')).toBeInTheDocument();
  });

  it('mostra erro, sem quebrar, quando o backend está fora do ar', async () => {
    mockFetch(() => Promise.reject(new TypeError('Failed to fetch')));
    renderComApp(<App />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'API indisponível: Não foi possível conectar à API',
    );
  });

  it('navega entre as páginas pelo menu', async () => {
    mockFetch(async () => Response.json({ status: 'UP' }));
    renderComApp(<App />);

    await userEvent.click(screen.getByRole('link', { name: 'Contas' }));
    expect(screen.getByRole('heading', { name: 'Contas' })).toBeInTheDocument();
  });

  it('mostra a página 404 em rota inexistente', () => {
    renderComApp(<App />, { rota: '/nao-existe' });
    expect(screen.getByRole('heading', { name: 'Página não encontrada' })).toBeInTheDocument();
  });

  it('o seletor de mês avança e volta', async () => {
    mockFetch(async () => Response.json({ status: 'UP' }));
    renderComApp(<App />);

    const rotulo = screen.getByText(/ de \d{4}$/);
    const inicial = rotulo.textContent;
    await userEvent.click(screen.getByRole('button', { name: 'Próximo mês' }));
    expect(rotulo.textContent).not.toBe(inicial);
    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
    expect(rotulo.textContent).toBe(inicial);
  });
});
