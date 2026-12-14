import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_AUTH } from '@/api/rotas';
import { backendFalso } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';
import { sessaoMutavel, usuarioFalso } from '@/test/usuarios';

afterEach(() => vi.restoreAllMocks());

describe('AguardandoAprovacao', () => {
  it('mostra o e-mail do cadastro', async () => {
    const sessao = sessaoMutavel(usuarioFalso({ situacao: 'PENDENTE' }));
    backendFalso({ [ROTAS_AUTH.me]: sessao.responder });
    renderComApp(<App />);

    expect(await screen.findByText('ana@exemplo.com')).toBeInTheDocument();
  });

  it('"Verificar de novo" leva ao app quando o cadastro já foi aprovado', async () => {
    const sessao = sessaoMutavel(usuarioFalso({ situacao: 'PENDENTE' }));
    backendFalso({ [ROTAS_AUTH.me]: sessao.responder });
    renderComApp(<App />);

    const botao = await screen.findByRole('button', { name: 'Verificar de novo' });
    sessao.definir(usuarioFalso({ situacao: 'APROVADO' }));
    await userEvent.click(botao);

    expect(await screen.findByRole('heading', { name: 'Dashboard' })).toBeInTheDocument();
  });

  it('"Sair" encerra a sessão e volta para o login', async () => {
    const sessao = sessaoMutavel(usuarioFalso({ situacao: 'PENDENTE' }));
    const fetchMock = backendFalso({
      [ROTAS_AUTH.me]: sessao.responder,
      [ROTAS_AUTH.logout]: () => {
        sessao.definir(null);
        return new Response(null, { status: 204 });
      },
    });
    renderComApp(<App />);

    await userEvent.click(await screen.findByRole('button', { name: 'Sair' }));

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([url]) => url === ROTAS_AUTH.logout)).toBe(true);
  });

  it('se o logout falhar, avisa e não finge que saiu', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: () => Response.json(usuarioFalso({ situacao: 'PENDENTE' })),
      [ROTAS_AUTH.logout]: () => Response.json({}, { status: 500 }),
    });
    renderComApp(<App />);

    await userEvent.click(await screen.findByRole('button', { name: 'Sair' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível sair. Tente de novo.',
    );
    expect(screen.getByRole('heading', { name: 'Aguardando aprovação' })).toBeInTheDocument();
  });
});
