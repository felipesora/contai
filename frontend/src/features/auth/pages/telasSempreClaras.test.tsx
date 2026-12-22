import { act, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_AUTH } from '@/api/rotas';
import { escolherTema, temaEscolhido } from '@/lib/tema';
import { backendFalso } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';
import { sessaoMutavel, usuarioFalso } from '@/test/usuarios';

const escuro = () => document.documentElement.classList.contains('escuro');
const logos = () => screen.getAllByAltText('ContAI').map((logo) => logo.getAttribute('src'));

beforeEach(() => escolherTema('escuro'));
afterEach(() => {
  vi.restoreAllMocks();
  act(() => escolherTema('sistema'));
});

describe('com o tema escuro escolhido', () => {
  it.each(['/login', '/cadastro'])('%s fica claro, com a logo do fundo claro', async (rota) => {
    backendFalso({ [ROTAS_AUTH.me]: sessaoMutavel(null).responder });
    renderComApp(<App />, { rota });
    await screen.findByLabelText('E-mail');

    expect(escuro()).toBe(false);
    expect(logos()).toContainEqual(expect.stringContaining('contai-logo-verde'));
  });

  it('entrar volta ao escuro, e a escolha não muda', async () => {
    const sessao = sessaoMutavel(null);
    backendFalso({
      [ROTAS_AUTH.me]: sessao.responder,
      [ROTAS_AUTH.login]: () => {
        sessao.definir(usuarioFalso());
        return Response.json(usuarioFalso());
      },
    });
    renderComApp(<App />, { rota: '/login' });
    await userEvent.type(await screen.findByLabelText('E-mail'), 'ana@exemplo.com');
    await userEvent.type(screen.getByLabelText('Senha'), 'senha-qualquer');
    expect(escuro()).toBe(false);
    await userEvent.click(screen.getByRole('button', { name: 'Entrar' }));

    await screen.findByRole('heading', { name: 'Painel' });
    expect(escuro()).toBe(true);
    expect(temaEscolhido()).toBe('escuro');
  });

  it('as outras telas de acesso seguem o tema', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: sessaoMutavel(usuarioFalso({ situacao: 'PENDENTE' })).responder,
    });
    renderComApp(<App />);
    await screen.findByRole('heading', { name: 'Aguardando aprovação' });

    expect(escuro()).toBe(true);
    expect(logos()).not.toContainEqual(expect.stringContaining('contai-logo-verde'));
  });
});
