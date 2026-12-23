import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CARTOES } from '@/api/rotas';
import {
  backendCartoes,
  cartaoFalso,
  contaFalsa,
  faturaFalsa,
} from '@/features/cartao/test/backendCartoes';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const abrir = (rota = '/cartoes') => renderComApp(<App />, { rota });
const lista = () => screen.findByRole('list', { name: 'Cartões' });

describe('Cartoes', () => {
  it('cada cartão tem o desenho com a cor do banco', async () => {
    backendCartoes({ ativos: [cartaoFalso(), cartaoFalso({ id: 'k-2', nome: 'Itaú da Maria' })] });
    abrir();

    const cartoes = await lista();
    const desenho = (nome: string) =>
      within(cartoes).getByText(nome, { selector: 'p' }).closest('[style]');
    expect(desenho('Nubank')).toHaveStyle({ backgroundColor: '#820ad1' });
    expect(desenho('Itaú da Maria')).toHaveStyle({ backgroundColor: '#ec7000' });
  });

  it('cada cartão leva à nova compra e às faturas anteriores', async () => {
    backendCartoes({ ativos: [cartaoFalso()] });
    abrir();

    const cartoes = await lista();
    expect(within(cartoes).getByRole('link', { name: 'Nova compra em Nubank' })).toHaveAttribute(
      'href',
      '/cartoes/k-1/compras/nova',
    );
    // A fatura atual é a de janeiro de 2027: as anteriores começam em dezembro
    expect(within(cartoes).getByRole('link', { name: 'Ver faturas anteriores' })).toHaveAttribute(
      'href',
      '/cartoes/k-1?fatura=2026-12',
    );
  });

  it('sem limite e sem fatura a pagar: só a fatura atual', async () => {
    backendCartoes({ ativos: [cartaoFalso()] });
    abrir();

    const cartoes = await lista();
    expect(cartoes).toHaveTextContent('Nubank');
    expect(cartoes).toHaveTextContent('Paga com Inter');
    expect(cartoes).toHaveTextContent(/R\$\s350,00/);
    expect(cartoes).toHaveTextContent('Fecha em 11/01/2027 · Vence em 18/01/2027');
    expect(cartoes).not.toHaveTextContent('Disponível');
    expect(cartoes).not.toHaveTextContent('A pagar');
  });

  it('com limite, mostra quanto está disponível ou quanto passou', async () => {
    backendCartoes({
      ativos: [
        cartaoFalso({ limite: '5000.00', limiteDisponivel: '4650.00' }),
        cartaoFalso({ id: 'k-2', nome: 'Itaú', limite: '300.00', limiteDisponivel: '-50.00' }),
      ],
    });
    abrir();

    const cartoes = await lista();
    expect(cartoes).toHaveTextContent(/Disponível: R\$\s4\.650,00 de R\$\s5\.000,00/);
    expect(cartoes).toHaveTextContent(/Passou do limite de R\$\s300,00 em R\$\s50,00/);
  });

  it('destaca as faturas a pagar, dizendo a que já venceu', async () => {
    backendCartoes({
      ativos: [
        cartaoFalso({
          aPagar: [
            faturaFalsa({
              mesReferencia: '2026-11',
              vencimento: '2026-11-17',
              situacao: 'ATRASADA',
              total: '-120.00',
            }),
            faturaFalsa({
              mesReferencia: '2026-12',
              vencimento: '2026-12-21',
              situacao: 'FECHADA',
              total: '-800.00',
            }),
          ],
        }),
      ],
    });
    abrir();

    const aPagar = await screen.findByRole('list', { name: 'Faturas a pagar de Nubank' });
    const [novembro, dezembro] = within(aPagar).getAllByRole('listitem');
    expect(novembro).toHaveTextContent('fatura de novembro de 2026');
    expect(novembro).toHaveTextContent('Venceu em 17/11/2026');
    expect(dezembro).toHaveTextContent('Vence em 21/12/2026');
    expect(dezembro).toHaveTextContent(/R\$\s800,00/);
  });

  it('fatura zerada e fatura com crédito', async () => {
    backendCartoes({
      ativos: [
        cartaoFalso({ faturaAtual: faturaFalsa({ total: '0.00' }) }),
        cartaoFalso({ id: 'k-2', nome: 'Itaú', faturaAtual: faturaFalsa({ total: '30.00' }) }),
      ],
    });
    abrir();

    const cartoes = await lista();
    expect(cartoes).toHaveTextContent(/R\$\s0,00/);
    expect(cartoes).toHaveTextContent(/R\$\s30,00 a seu favor/);
  });

  it('avisa quando a conta que paga foi arquivada', async () => {
    backendCartoes({
      ativos: [cartaoFalso({ conta: { id: 'c-9', nome: 'Antiga', arquivada: true } })],
    });
    abrir();

    expect(await screen.findByText('Conta arquivada. Escolha outra.')).toBeInTheDocument();
  });

  it('arquiva com confirmação, e o cartão sai da lista', async () => {
    const ativos = [cartaoFalso()];
    backendCartoes({
      ativos,
      escritas: {
        [`POST ${ROTAS_CARTOES.arquivar('k-1')}`]: () => {
          ativos.pop();
          return new Response(null, { status: 204 });
        },
      },
    });
    abrir();

    await userEvent.click(await screen.findByRole('button', { name: 'Arquivar Nubank' }));
    const dialogo = within(screen.getByRole('dialog', { name: 'Arquivar cartão' }));
    await userEvent.click(dialogo.getByRole('button', { name: 'Arquivar cartão' }));

    expect(await screen.findByText('Você ainda não tem cartões.')).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(screen.getByText('Cartão Nubank arquivado.')).toBeInTheDocument();
  });

  it('com fatura por pagar, o arquivamento é recusado dentro do diálogo', async () => {
    const mensagem = 'O cartão tem faturas por pagar.';
    backendCartoes({
      ativos: [cartaoFalso()],
      escritas: { [`POST ${ROTAS_CARTOES.arquivar('k-1')}`]: () => erroJson(422, mensagem) },
    });
    abrir();

    await userEvent.click(await screen.findByRole('button', { name: 'Arquivar Nubank' }));
    const dialogo = within(screen.getByRole('dialog', { name: 'Arquivar cartão' }));
    await userEvent.click(dialogo.getByRole('button', { name: 'Arquivar cartão' }));

    expect(await dialogo.findByText(mensagem)).toBeInTheDocument();
  });

  it('exclui com confirmação', async () => {
    const ativos = [cartaoFalso()];
    backendCartoes({
      ativos,
      escritas: {
        [`DELETE ${ROTAS_CARTOES.cartao('k-1')}`]: () => {
          ativos.pop();
          return new Response(null, { status: 204 });
        },
      },
    });
    abrir();

    await userEvent.click(await screen.findByRole('button', { name: 'Excluir Nubank' }));
    await userEvent.click(screen.getByRole('button', { name: 'Excluir cartão' }));

    expect(await screen.findByText('Você ainda não tem cartões.')).toBeInTheDocument();
    // O botão saiu com o cartão: o foco não pode voltar para o começo da página
    await waitFor(() =>
      expect(screen.getByRole('heading', { name: 'Seus cartões' })).toHaveFocus(),
    );
    expect(screen.getByText('Cartão Nubank excluído.')).toBeInTheDocument();
  });

  it('exclusão recusada oferece arquivar, com o motivo da API', async () => {
    const motivo = 'O cartão tem compras e não pode ser excluído: arquive o cartão.';
    backendCartoes({
      ativos: [cartaoFalso()],
      escritas: { [`DELETE ${ROTAS_CARTOES.cartao('k-1')}`]: () => erroJson(422, motivo) },
    });
    abrir();

    await userEvent.click(await screen.findByRole('button', { name: 'Excluir Nubank' }));
    await userEvent.click(screen.getByRole('button', { name: 'Excluir cartão' }));

    const dialogo = within(await screen.findByRole('dialog', { name: 'Arquivar cartão' }));
    expect(dialogo.getByText(motivo)).toBeInTheDocument();
  });

  it('carregando e erro com "Tentar de novo"', async () => {
    let falhar = true;
    backendCartoes({
      extras: {
        [ROTAS_CARTOES.cartoes]: () =>
          falhar ? erroJson(500, 'Fora do ar') : Response.json([cartaoFalso()]),
      },
    });
    abrir();

    expect(await screen.findByText('Carregando cartões…')).toBeInTheDocument();
    const tentar = await screen.findByRole('button', { name: 'Tentar de novo' });
    falhar = false;
    await userEvent.click(tentar);
    expect(await lista()).toBeInTheDocument();
  });

  it('sem cartões, convida a cadastrar; sem contas, a criar a primeira conta', async () => {
    backendCartoes({ contas: [contaFalsa()] });
    const { unmount } = abrir();
    expect(
      await screen.findByRole('link', { name: 'Cadastrar o primeiro cartão' }),
    ).toHaveAttribute('href', '/cartoes/novo');
    unmount();

    vi.restoreAllMocks();
    backendCartoes({ contas: [] });
    abrir();
    expect(await screen.findByRole('link', { name: 'Criar a primeira conta' })).toHaveAttribute(
      'href',
      '/contas/nova',
    );
  });
});

describe('CartoesArquivados', () => {
  it('desarquiva, e o cartão sai da lista', async () => {
    const arquivados = [cartaoFalso({ arquivado: true })];
    backendCartoes({
      arquivados,
      escritas: {
        [`POST ${ROTAS_CARTOES.desarquivar('k-1')}`]: () => {
          arquivados.pop();
          return new Response(null, { status: 204 });
        },
      },
    });
    abrir('/cartoes/arquivados');

    await userEvent.click(await screen.findByRole('button', { name: 'Desarquivar Nubank' }));

    await waitFor(() =>
      expect(screen.getByText('Você não tem cartões arquivados.')).toBeInTheDocument(),
    );
    expect(screen.getByText('Cartão Nubank desarquivado.')).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Lista de arquivados' })).toHaveFocus();
  });

  it('erro ao desarquivar aparece na linha', async () => {
    backendCartoes({
      arquivados: [cartaoFalso({ arquivado: true })],
      escritas: {
        [`POST ${ROTAS_CARTOES.desarquivar('k-1')}`]: () =>
          erroJson(422, 'O cartão já está ativo.'),
      },
    });
    abrir('/cartoes/arquivados');

    await userEvent.click(await screen.findByRole('button', { name: 'Desarquivar Nubank' }));

    expect(await screen.findByText('O cartão já está ativo.')).toBeInTheDocument();
  });

  it('erro ao carregar mostra "Tentar de novo"', async () => {
    backendCartoes({ extras: { [ROTAS_CARTOES.arquivados]: () => erroJson(500, 'Fora do ar') } });
    abrir('/cartoes/arquivados');

    expect(await screen.findByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });
});
