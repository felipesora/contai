import { lazy, Suspense } from 'react';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Link, MemoryRouter, Route, Routes } from 'react-router-dom';
import { Layout } from '@/components/layout/Layout';
import { ouvirVersaoNova } from '@/lib/versaoNova';
import { ErroDeTela } from './ErroDeTela';

const SEM_CARREGAR = 'Não foi possível abrir esta tela. Verifique sua internet.';

/** Como o Vite faz: avisa com o evento e relança o mesmo erro. */
function telaQueNaoCarrega() {
  return lazy(async () => {
    const erro = new Error('Failed to fetch dynamically imported module');
    window.dispatchEvent(Object.assign(new Event('vite:preloadError'), { payload: erro }));
    throw erro;
  });
}

function TelaComBug(): never {
  throw new Error('bug na tela');
}

const recarregar = vi.fn();
let cancelar: () => void;

beforeEach(() => {
  sessionStorage.clear();
  vi.spyOn(console, 'error').mockImplementation(() => {}); // o React registra o erro capturado
  cancelar = ouvirVersaoNova(recarregar);
});
afterEach(() => {
  cancelar();
  vi.restoreAllMocks();
  recarregar.mockReset();
});

it('sem internet, mostra o aviso no lugar do branco e o botão recarrega', async () => {
  vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(false);
  const Tela = telaQueNaoCarrega();
  const tentarDeNovo = vi.fn();
  render(
    <ErroDeTela aoTentarDeNovo={tentarDeNovo}>
      <Suspense>
        <Tela />
      </Suspense>
    </ErroDeTela>,
  );

  expect(await screen.findByRole('alert')).toHaveTextContent(SEM_CARREGAR);
  await userEvent.click(screen.getByRole('button', { name: 'Tentar de novo' }));
  expect(tentarDeNovo).toHaveBeenCalledOnce();
});

it('enquanto a página recarrega, não pisca o erro', async () => {
  const Tela = telaQueNaoCarrega();
  render(
    <ErroDeTela>
      <Suspense>
        <Tela />
      </Suspense>
    </ErroDeTela>,
  );

  expect(await screen.findByRole('status')).toHaveTextContent('Carregando…');
  expect(recarregar).toHaveBeenCalledOnce();
  expect(screen.queryByRole('alert')).not.toBeInTheDocument();
});

it('erro no código da tela não culpa a internet nem recarrega', () => {
  render(
    <ErroDeTela>
      <TelaComBug />
    </ErroDeTela>,
  );

  expect(screen.getByRole('alert')).toHaveTextContent('Algo deu errado nesta tela.');
  expect(recarregar).not.toHaveBeenCalled();
});

it('no layout, o menu continua e ir para outra tela tira o erro', async () => {
  render(
    <MemoryRouter initialEntries={['/quebrada']}>
      <Link to="/boa">Ir para a boa</Link>
      <Routes>
        <Route element={<Layout usuario={() => null} />}>
          <Route path="quebrada" element={<TelaComBug />} />
          <Route path="boa" element={<h1>Tela boa</h1>} />
        </Route>
      </Routes>
    </MemoryRouter>,
  );
  expect(screen.getByRole('alert')).toBeInTheDocument();
  expect(screen.getAllByRole('navigation').length).toBeGreaterThan(0);

  await userEvent.click(screen.getByRole('link', { name: 'Ir para a boa' }));

  expect(await screen.findByRole('heading', { name: 'Tela boa' })).toBeInTheDocument();
  expect(screen.queryByRole('alert')).not.toBeInTheDocument();
});
