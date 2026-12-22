import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import type { Usuario } from '@/features/auth/api/auth';
import { ROTAS_AUTH } from '@/api/rotas';
import { backendFalso, erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

const pendente: Usuario = {
  id: '1',
  nome: 'Ana',
  email: 'ana@exemplo.com',
  papel: 'USUARIO',
  situacao: 'PENDENTE',
  senhaTemporaria: false,
  criadoEm: '2026-12-01T00:00:00Z',
};

const SENHA_COMUM = 'Essa senha é muito comum e fácil de adivinhar. Escolha outra.';

const semSessao = () => new Response(null, { status: 401 });

afterEach(() => vi.restoreAllMocks());

async function preencherEEnviar(senha = 'senha-forte-123', confirmacao = senha) {
  await userEvent.type(await screen.findByLabelText('Nome completo'), 'Ana');
  await userEvent.type(screen.getByLabelText('E-mail'), 'ana@exemplo.com');
  await userEvent.type(screen.getByLabelText('Senha'), senha);
  await userEvent.type(screen.getByLabelText('Confirmar senha'), confirmacao);
  await userEvent.click(screen.getByRole('button', { name: 'Criar conta' }));
}

describe('Cadastro', () => {
  it('cada campo de senha tem seu placeholder e seu botão de mostrar', async () => {
    backendFalso({ [ROTAS_AUTH.me]: semSessao });
    renderComApp(<App />, { rota: '/cadastro' });

    expect(await screen.findByLabelText('Senha')).toHaveAttribute('placeholder', 'Crie uma senha');
    expect(screen.getByLabelText('Confirmar senha')).toHaveAttribute(
      'placeholder',
      'Repita a senha',
    );
    expect(screen.getAllByRole('button', { name: 'Mostrar senha' })).toHaveLength(2);
  });

  it('recusa quando a confirmação não confere com a senha', async () => {
    const fetchMock = backendFalso({ [ROTAS_AUTH.me]: semSessao });
    renderComApp(<App />, { rota: '/cadastro' });

    await preencherEEnviar('senha-forte-123', 'senha-forte-124');

    expect(await screen.findByText('As senhas não conferem.')).toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([url]) => url === ROTAS_AUTH.cadastro)).toBe(false);
  });

  it('valida a senha curta sem chamar o backend', async () => {
    const fetchMock = backendFalso({ [ROTAS_AUTH.me]: semSessao });
    renderComApp(<App />, { rota: '/cadastro' });

    await preencherEEnviar('curta');

    expect(
      await screen.findByText('A senha precisa ter no mínimo 8 caracteres.'),
    ).toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([url]) => url === ROTAS_AUTH.cadastro)).toBe(false);
  });

  it('cria a conta, entra e mostra a tela de espera', async () => {
    let logado = false;
    const fetchMock = backendFalso({
      [ROTAS_AUTH.me]: () => (logado ? Response.json(pendente) : semSessao()),
      [ROTAS_AUTH.cadastro]: () => Response.json(pendente, { status: 201 }),
      [ROTAS_AUTH.login]: () => {
        logado = true;
        return new Response(null, { status: 204 });
      },
    });
    renderComApp(<App />, { rota: '/cadastro' });

    await preencherEEnviar();

    expect(
      await screen.findByRole('heading', { name: 'Aguardando aprovação' }),
    ).toBeInTheDocument();
    const corpo = fetchMock.mock.calls.find(([url]) => url === ROTAS_AUTH.cadastro)?.[1]?.body;
    expect(JSON.parse(corpo as string)).toEqual({
      nome: 'Ana',
      email: 'ana@exemplo.com',
      senha: 'senha-forte-123',
    });
  });

  it('mostra o erro do backend quando o e-mail já tem conta', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: semSessao,
      [ROTAS_AUTH.cadastro]: () => erroJson(422, 'Já existe uma conta com este e-mail.'),
    });
    renderComApp(<App />, { rota: '/cadastro' });

    await preencherEEnviar();

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Já existe uma conta com este e-mail.',
    );
  });

  it('explica a regra da senha antes de a pessoa errar', async () => {
    backendFalso({ [ROTAS_AUTH.me]: semSessao });
    renderComApp(<App />, { rota: '/cadastro' });

    expect(
      await screen.findByText(
        'No mínimo 8 caracteres. Uma frase curta é mais segura e fácil de lembrar.',
      ),
    ).toBeInTheDocument();
  });

  it('avisa quando o backend recusa a senha comum e mantém o que foi digitado', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: semSessao,
      [ROTAS_AUTH.cadastro]: () => erroJson(422, SENHA_COMUM),
    });
    renderComApp(<App />, { rota: '/cadastro' });

    await preencherEEnviar('senha123');

    expect(await screen.findByRole('alert')).toHaveTextContent(SENHA_COMUM);
    expect(screen.getByLabelText('Nome completo')).toHaveValue('Ana');
    expect(screen.getByLabelText('E-mail')).toHaveValue('ana@exemplo.com');
    expect(screen.getByLabelText('Senha')).toHaveValue('senha123');
  });

  it('mostra embaixo do campo o erro de validação do backend', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: semSessao,
      [ROTAS_AUTH.cadastro]: () =>
        erroJson(400, 'Dados inválidos', [{ campo: 'email', mensagem: 'E-mail recusado.' }]),
    });
    renderComApp(<App />, { rota: '/cadastro' });

    await preencherEEnviar();

    expect(await screen.findByText('E-mail recusado.')).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('se o login automático falhar, manda para o login com aviso', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: semSessao,
      [ROTAS_AUTH.cadastro]: () => Response.json(pendente, { status: 201 }),
      [ROTAS_AUTH.login]: () => erroJson(500, 'Erro interno'),
    });
    renderComApp(<App />, { rota: '/cadastro' });

    await preencherEEnviar();

    expect(
      await screen.findByText('Conta criada. Entre com seu e-mail e senha.'),
    ).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Entrar' })).toBeInTheDocument();
  });
});
