import { act, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_AUTH } from '@/api/rotas';
import { escolherTema } from '@/lib/tema';
import { ocultarValores } from '@/lib/valoresOcultos';
import { backendFalso, erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';
import { usuarioFalso } from '@/test/usuarios';

afterEach(() => vi.restoreAllMocks());

const ana = usuarioFalso();

function backend(trocar: () => Response = () => Response.json(ana)) {
  return backendFalso({
    [ROTAS_AUTH.me]: () => Response.json(ana),
    [ROTAS_AUTH.trocarSenha]: trocar,
  });
}

async function preencherEEnviar(atual: string, nova: string, confirmacao = nova) {
  if (atual) await userEvent.type(await screen.findByLabelText('Senha atual'), atual);
  await userEvent.type(screen.getByLabelText('Nova senha'), nova);
  await userEvent.type(screen.getByLabelText('Confirmar nova senha'), confirmacao);
  await userEvent.click(screen.getByRole('button', { name: 'Salvar senha nova' }));
}

const abrir = () => {
  renderComApp(<App />, { rota: '/configuracoes' });
  return screen.findByRole('heading', { name: 'Segurança' });
};

describe('Configurações: segurança', () => {
  it('o menu do usuário leva para a tela, que avisa sobre os outros aparelhos', async () => {
    backend();
    renderComApp(<App />);

    const menu = await screen.findByRole('button', { name: /^Menu de / });
    await userEvent.click(menu);
    const doMenu = within(menu.parentElement!);
    await userEvent.click(doMenu.getByRole('link', { name: 'Configurações' }));

    expect(await screen.findByRole('heading', { name: 'Segurança' })).toBeInTheDocument();
    expect(screen.getByText(/outros aparelhos conectados precisarão entrar de novo/)).toBeVisible();
    expect(screen.getByLabelText('Senha atual')).toHaveAttribute(
      'placeholder',
      'Digite sua senha atual',
    );
  });

  it('troca a senha, mostra sucesso e continua logado na mesma tela', async () => {
    const fetchMock = backend();
    await abrir();

    await preencherEEnviar('senha-antiga-123', 'minha-senha-nova');

    expect(await within(screen.getByRole('main')).findByRole('status')).toHaveTextContent(
      'Senha alterada.',
    );
    expect(screen.getByRole('heading', { name: 'Configurações' })).toBeInTheDocument();
    expect(screen.getByLabelText('Senha atual')).toHaveValue('');
    const corpo = fetchMock.mock.calls.find(([url]) => url === ROTAS_AUTH.trocarSenha)?.[1]?.body;
    expect(JSON.parse(String(corpo))).toEqual({
      senhaAtual: 'senha-antiga-123',
      novaSenha: 'minha-senha-nova',
    });
  });

  it('pede a senha atual com a mensagem certa', async () => {
    backend();
    await abrir();

    await preencherEEnviar('', 'minha-senha-nova');

    expect(await screen.findByText('Informe a senha atual.')).toBeInTheDocument();
  });

  it('mostra o erro de senha atual incorreta', async () => {
    backend(() => erroJson(422, 'A senha atual está incorreta.'));
    await abrir();

    await preencherEEnviar('errada-1234', 'minha-senha-nova');

    expect(await screen.findByRole('alert')).toHaveTextContent('A senha atual está incorreta.');
    expect(within(screen.getByRole('main')).queryByRole('status')).not.toBeInTheDocument();
  });

  it('avisa quando o backend recusa a senha comum e mantém o que foi digitado', async () => {
    const mensagem = 'Essa senha é muito comum e fácil de adivinhar. Escolha outra.';
    backend(() => erroJson(422, mensagem));
    await abrir();

    await preencherEEnviar('senha-antiga-123', 'senha123');

    expect(await screen.findByRole('alert')).toHaveTextContent(mensagem);
    expect(screen.getByLabelText('Senha atual')).toHaveValue('senha-antiga-123');
    expect(screen.getByLabelText('Nova senha')).toHaveValue('senha123');
  });

  it('mostra o erro de muitas tentativas', async () => {
    backend(() => erroJson(422, 'Muitas tentativas erradas. Tente novamente em alguns minutos.'));
    await abrir();

    await preencherEEnviar('errada-1234', 'minha-senha-nova');

    expect(await screen.findByRole('alert')).toHaveTextContent('Muitas tentativas erradas.');
  });

  it('quem tem senha temporária continua preso na troca obrigatória', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: () => Response.json(usuarioFalso({ senhaTemporaria: true })),
    });
    renderComApp(<App />, { rota: '/alterar-senha' });

    expect(await screen.findByRole('heading', { name: 'Crie uma senha nova' })).toBeInTheDocument();
    expect(screen.getByLabelText('Senha temporária')).toBeInTheDocument();
    expect(screen.queryByRole('navigation', { name: 'Menu principal' })).not.toBeInTheDocument();
  });
});

describe('Configurações: aparência e perfil', () => {
  afterEach(() => {
    act(() => {
      escolherTema('sistema');
      ocultarValores(false);
    });
    localStorage.clear();
  });

  it('o endereço antigo de alterar senha traz para cá', async () => {
    backend();
    renderComApp(<App />, { rota: '/alterar-senha' });
    expect(await screen.findByRole('heading', { name: 'Configurações' })).toBeInTheDocument();
  });

  it('começa em Sistema; escolher o escuro vale na hora e fica salvo', async () => {
    backend();
    await abrir();
    const grupo = within(screen.getByRole('group', { name: 'Tema' }));
    expect(grupo.getByRole('radio', { name: 'Sistema' })).toBeChecked();

    await userEvent.click(grupo.getByRole('radio', { name: 'Escuro' }));

    expect(grupo.getByRole('radio', { name: 'Escuro' })).toBeChecked();
    expect(document.documentElement).toHaveClass('escuro');
    expect(localStorage.getItem('contai.tema')).toBe('escuro');
  });

  it('tem as quatro opções de tema, e as setas do teclado passam por todas', async () => {
    backend();
    await abrir();
    const grupo = screen.getByRole('group', { name: 'Tema' });
    expect(grupo).toHaveAccessibleDescription(/claro das 6h às 18h/);
    const opcoes = within(grupo).getAllByRole('radio');
    const nomes = ['Claro', 'Escuro', 'Sistema', 'Horário'];
    opcoes.forEach((opcao, i) => expect(opcao).toHaveAccessibleName(nomes[i]));

    act(() => opcoes[2].focus());
    for (const i of [3, 0, 1, 2]) {
      await userEvent.keyboard('{ArrowRight}');
      expect(opcoes[i]).toBeChecked();
    }
  });

  it('mostra nome e e-mail só para ler', async () => {
    backend();
    await abrir();
    const perfil = within(screen.getByRole('region', { name: 'Perfil' }));
    expect(perfil.getByText(ana.nome)).toBeInTheDocument();
    expect(perfil.getByText(ana.email)).toBeInTheDocument();
    expect(perfil.queryByRole('textbox')).not.toBeInTheDocument();
  });

  it('a opção de ocultar valores liga pelo teclado e fica salva', async () => {
    backend();
    await abrir();
    const opcao = screen.getByRole('checkbox', { name: 'Ocultar valores' });
    expect(opcao).toHaveAccessibleDescription(/perto de outras pessoas/);
    opcao.focus();
    await userEvent.keyboard(' ');
    expect(opcao).toBeChecked();
    expect(localStorage.getItem('contai.valores-ocultos')).toBe('sim');
  });
});
