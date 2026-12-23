import { act, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_AUTH } from '@/api/rotas';
import { ouvirInstalacao } from '@/lib/instalacao';
import { backendFalso } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';
import { usuarioFalso } from '@/test/usuarios';

const IPHONE = 'Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) Safari/604.1';
const MAC = 'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) Safari/605.1.15';

let cancelar: () => void;
beforeEach(() => {
  cancelar = ouvirInstalacao();
});
afterEach(() => {
  act(() => cancelar());
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
  Reflect.deleteProperty(navigator, 'standalone');
  Reflect.deleteProperty(navigator, 'maxTouchPoints');
});

function aparelho(userAgent: string, toques = 0) {
  vi.spyOn(navigator, 'userAgent', 'get').mockReturnValue(userAgent);
  Object.defineProperty(navigator, 'maxTouchPoints', { value: toques, configurable: true });
}

/** O navegador oferece a instalação, como o Chrome faz ao abrir a página. */
function oferecerInstalacao() {
  const prompt = vi.fn().mockResolvedValue({ outcome: 'dismissed' });
  const evento = Object.assign(new Event('beforeinstallprompt', { cancelable: true }), { prompt });
  act(() => void window.dispatchEvent(evento));
  return { prompt, evento };
}

async function abrirConfiguracoes() {
  backendFalso({ [ROTAS_AUTH.me]: () => Response.json(usuarioFalso()) });
  renderComApp(<App />, { rota: '/configuracoes' });
  await screen.findByRole('heading', { name: 'Configurações' });
}

const secao = () => within(screen.getByRole('region', { name: 'Instalar o app' }));
const botao = () => screen.queryByRole('button', { name: 'Instalar o ContAI' });
const semSecao = () =>
  expect(screen.queryByRole('region', { name: 'Instalar o app' })).not.toBeInTheDocument();

it('o convite chega antes de abrir Configurações, e o botão o usa uma vez só', async () => {
  const { prompt, evento } = oferecerInstalacao();
  await abrirConfiguracoes();
  expect(evento.defaultPrevented).toBe(true); // o navegador não mostra o próprio aviso

  await userEvent.click(botao()!);

  expect(prompt).toHaveBeenCalledOnce();
  expect(botao()).not.toBeInTheDocument();
  expect(secao().getByText(/no menu do navegador/)).toBeInTheDocument();
});

it('instalar por fora do botão também tira o botão', async () => {
  oferecerInstalacao();
  await abrirConfiguracoes();

  act(() => void window.dispatchEvent(new Event('appinstalled')));

  expect(botao()).not.toBeInTheDocument();
});

it.each([
  ['iPhone', IPHONE, 5],
  ['iPad que se identifica como Mac', MAC, 5],
])('%s: mostra o passo a passo', async (_, userAgent, toques) => {
  aparelho(userAgent, toques);
  await abrirConfiguracoes();

  expect(secao().getAllByRole('listitem')).toHaveLength(2);
  expect(secao().getByText('Compartilhar')).toBeInTheDocument();
  expect(secao().getByText('Adicionar à Tela de Início')).toBeInTheDocument();
});

it('Mac de verdade, sem convite: manda procurar no menu do navegador', async () => {
  aparelho(MAC);
  await abrirConfiguracoes();

  expect(secao().getByText(/no menu do navegador/)).toBeInTheDocument();
  expect(botao()).not.toBeInTheDocument();
});

it('aberto como app: a seção não aparece', async () => {
  vi.stubGlobal('matchMedia', (consulta: string) => ({
    matches: consulta === '(display-mode: standalone)',
    addEventListener: () => {},
    removeEventListener: () => {},
  }));
  await abrirConfiguracoes();

  semSecao();
});

it('aberto como app no iPhone: a seção não aparece', async () => {
  aparelho(IPHONE, 5);
  Object.defineProperty(navigator, 'standalone', { value: true, configurable: true });
  await abrirConfiguracoes();

  semSecao();
});
