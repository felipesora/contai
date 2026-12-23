import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CONTAS, ROTAS_RECORRENCIAS } from '@/api/rotas';
import type { Recorrencia } from '@/features/recorrencia/api/recorrencias';
import {
  backendRecorrencias,
  chamadas,
  contaFalsa,
  porMetodo,
  recorrenciaFalsa,
} from '@/features/recorrencia/test/backendRecorrencias';
import { formatarMes, mesAtual, somarMeses } from '@/lib/mes';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const nubank = contaFalsa();
const aluguel = recorrenciaFalsa({
  id: 'r-a',
  nome: 'Aluguel',
  categoria: { id: 'cat-m', nome: 'Moradia' },
});
const salario = recorrenciaFalsa({
  id: 'r-s',
  nome: 'Salário',
  tipo: 'RECEITA',
  valor: '4000.00',
  regra: { tipo: 'DIA_UTIL', numero: 5 },
  conta: { id: 'c-velha', nome: 'Conta antiga', arquivada: true },
});
const ipva = recorrenciaFalsa({
  id: 'r-i',
  nome: 'IPVA',
  valor: '-2345.67',
  frequencia: 'ANUAL',
  mesDoAno: 1,
  regra: { tipo: 'DIA_FIXO', numero: 15 },
});

const linha = (nome: string) =>
  within(screen.getByRole('list', { name: 'Recorrências' }))
    .getAllByRole('listitem')
    .find((li) => within(li).queryByText(nome) !== null)!;

describe('Recorrencias', () => {
  it('lista nome, valor, quando cai em palavras, conta e categoria', async () => {
    backendRecorrencias({ contas: [nubank], ativas: [aluguel, ipva, salario] });
    renderComApp(<App />, { rota: '/recorrencias' });

    await screen.findByRole('list', { name: 'Recorrências' });
    expect(within(linha('Aluguel')).getByText('-R$ 1.500,00')).toHaveClass('text-erro');
    expect(linha('Aluguel')).toHaveTextContent('todo dia 10 · Nubank · Moradia');
    expect(within(linha('Salário')).getByText('+R$ 4.000,00')).toHaveClass('text-sucesso');
    expect(linha('Salário')).toHaveTextContent('5º dia útil · Conta antiga · Sem categoria');
    expect(linha('IPVA')).toHaveTextContent('todo ano, 15 de janeiro');

    expect(within(linha('Aluguel')).getByRole('link', { name: 'Editar Aluguel' })).toHaveAttribute(
      'href',
      '/recorrencias/r-a/editar',
    );
    expect(screen.getByRole('link', { name: 'Recorrências encerradas' })).toHaveAttribute(
      'href',
      '/recorrencias/encerradas',
    );
  });

  it('com o fim marcado, mostra até quando vai; sem fim, não mostra nada', async () => {
    const fim = somarMeses(mesAtual(), 2);
    backendRecorrencias({ contas: [nubank], ativas: [{ ...aluguel, fim }, ipva] });
    renderComApp(<App />, { rota: '/recorrencias' });

    await screen.findByRole('list', { name: 'Recorrências' });
    expect(linha('Aluguel')).toHaveTextContent(`Termina em ${formatarMes(fim)}`);
    expect(linha('IPVA')).not.toHaveTextContent('Termina em');
  });

  it('o diálogo de encerrar diz para onde ela vai de acordo com o mês escolhido', async () => {
    const passado = somarMeses(mesAtual(), -1);
    const futuro = somarMeses(mesAtual(), 3);
    backendRecorrencias({ contas: [nubank], ativas: [{ ...aluguel, inicio: passado }] });
    renderComApp(<App />, { rota: '/recorrencias' });

    await userEvent.click(await screen.findByRole('button', { name: 'Encerrar Aluguel' }));
    const ultimoMes = screen.getByLabelText('Último mês');
    const continua = (mes: typeof futuro) =>
      `Ela continua em Cadastradas até o fim de ${formatarMes(mes)}. Depois, vai para Recorrências encerradas.`;
    expect(ultimoMes).toHaveAccessibleDescription(continua(mesAtual()));

    await userEvent.selectOptions(ultimoMes, futuro);
    expect(ultimoMes).toHaveAccessibleDescription(continua(futuro));

    await userEvent.selectOptions(ultimoMes, passado);
    expect(ultimoMes).toHaveAccessibleDescription(
      'Ela fica em Recorrências › Recorrências encerradas.',
    );
  });

  it('avisa quando a conta foi arquivada', async () => {
    backendRecorrencias({ contas: [nubank], ativas: [aluguel, salario] });
    renderComApp(<App />, { rota: '/recorrencias' });

    await screen.findByRole('list', { name: 'Recorrências' });
    expect(linha('Salário')).toHaveTextContent('Conta arquivada. Escolha outra.');
    expect(linha('Aluguel')).not.toHaveTextContent('Conta arquivada');
  });

  it('o menu tem "Recorrências" logo depois de "Lançamentos"', async () => {
    backendRecorrencias({ contas: [nubank] });
    renderComApp(<App />, { rota: '/recorrencias' });

    const menu = await screen.findByRole('navigation', { name: 'Menu principal' });
    const itens = within(menu)
      .getAllByRole('link')
      .map((link) => link.textContent);
    expect(itens.indexOf('Recorrências')).toBe(itens.indexOf('Lançamentos') + 1);
  });

  it('encerra no último mês escolhido, com o atual já escolhido, e ela fica na lista até lá', async () => {
    const proximo = somarMeses(mesAtual(), 1);
    const { corpos } = backendRecorrencias({
      contas: [nubank],
      ativas: [aluguel],
      extras: {
        [ROTAS_RECORRENCIAS.encerrar('r-a')]: () =>
          Response.json({ ...aluguel, fim: proximo, encerrada: false }),
      },
    });
    renderComApp(<App />, { rota: '/recorrencias' });

    await userEvent.click(await screen.findByRole('button', { name: 'Encerrar Aluguel' }));
    const dialogo = screen.getByRole('dialog', { name: 'Encerrar recorrência' });
    const ultimoMes = within(dialogo).getByLabelText('Último mês');
    expect(ultimoMes).toHaveValue(mesAtual());

    await userEvent.selectOptions(ultimoMes, proximo);
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Encerrar recorrência' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(corpos[ROTAS_RECORRENCIAS.encerrar('r-a')]).toEqual({ ultimoMes: proximo });
    expect(screen.getByRole('status')).toHaveTextContent(
      `Recorrência Aluguel vai até ${formatarMes(proximo)}.`,
    );
    expect(screen.getByRole('button', { name: 'Encerrar Aluguel' })).toBeInTheDocument();
  });

  it('encerrada num mês passado, sai da lista, e o foco vai para o título', async () => {
    const passado = somarMeses(mesAtual(), -1);
    const antiga = { ...aluguel, inicio: somarMeses(passado, -3) };
    let ativas: Recorrencia[] = [antiga];
    backendRecorrencias({
      contas: [nubank],
      extras: {
        [ROTAS_RECORRENCIAS.recorrencias]: () => Response.json(ativas),
        [ROTAS_RECORRENCIAS.encerrar('r-a')]: () => {
          ativas = [];
          return Response.json({ ...antiga, fim: passado, encerrada: true });
        },
      },
    });
    renderComApp(<App />, { rota: '/recorrencias' });

    await userEvent.click(await screen.findByRole('button', { name: 'Encerrar Aluguel' }));
    const dialogo = screen.getByRole('dialog', { name: 'Encerrar recorrência' });
    await userEvent.selectOptions(within(dialogo).getByLabelText('Último mês'), passado);
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Encerrar recorrência' }));

    expect(await screen.findByText('Recorrência Aluguel encerrada.')).toBeInTheDocument();
    expect(await screen.findByText('Você ainda não tem recorrências.')).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Cadastradas' })).toHaveFocus();
  });

  it('mostra no diálogo o erro da API ao encerrar', async () => {
    backendRecorrencias({
      contas: [nubank],
      ativas: [aluguel],
      extras: {
        [ROTAS_RECORRENCIAS.encerrar('r-a')]: () =>
          erroJson(422, 'O último mês não pode ser antes do último mês confirmado.'),
      },
    });
    renderComApp(<App />, { rota: '/recorrencias' });

    await userEvent.click(await screen.findByRole('button', { name: 'Encerrar Aluguel' }));
    const dialogo = screen.getByRole('dialog', { name: 'Encerrar recorrência' });
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Encerrar recorrência' }));

    expect(await within(dialogo).findByRole('alert')).toHaveTextContent(
      'O último mês não pode ser antes do último mês confirmado.',
    );
  });

  it('exclui com confirmação', async () => {
    let ativas: Recorrencia[] = [aluguel, ipva];
    const { fetchMock } = backendRecorrencias({
      contas: [nubank],
      extras: {
        [ROTAS_RECORRENCIAS.recorrencias]: () => Response.json(ativas),
        [ROTAS_RECORRENCIAS.recorrencia('r-i')]: porMetodo({
          DELETE: () => {
            ativas = [aluguel];
            return new Response(null, { status: 204 });
          },
        }),
      },
    });
    renderComApp(<App />, { rota: '/recorrencias' });

    await userEvent.click(await screen.findByRole('button', { name: 'Excluir IPVA' }));
    const dialogo = screen.getByRole('dialog', { name: 'Excluir recorrência' });
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Excluir recorrência' }));

    await waitFor(() => expect(screen.queryByText('IPVA')).not.toBeInTheDocument());
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(chamadas(fetchMock)).toContain(`DELETE ${ROTAS_RECORRENCIAS.recorrencia('r-i')}`);
    expect(screen.getByRole('status')).toHaveTextContent('Recorrência IPVA excluída.');
    expect(screen.getByRole('heading', { name: 'Cadastradas' })).toHaveFocus();
  });

  it('excluir recusado por ter meses confirmados oferece encerrar', async () => {
    const { fetchMock } = backendRecorrencias({
      contas: [nubank],
      ativas: [aluguel],
      extras: {
        [ROTAS_RECORRENCIAS.recorrencia('r-a')]: porMetodo({
          DELETE: () =>
            erroJson(422, 'Esta recorrência já tem meses confirmados e não pode ser excluída.'),
        }),
        [ROTAS_RECORRENCIAS.encerrar('r-a')]: () => Response.json(aluguel),
      },
    });
    renderComApp(<App />, { rota: '/recorrencias' });

    await userEvent.click(await screen.findByRole('button', { name: 'Excluir Aluguel' }));
    await userEvent.click(
      within(screen.getByRole('dialog', { name: 'Excluir recorrência' })).getByRole('button', {
        name: 'Excluir recorrência',
      }),
    );

    const dialogo = await screen.findByRole('dialog', { name: 'Encerrar recorrência' });
    expect(dialogo).toHaveTextContent('já tem meses confirmados e por isso não pode ser excluída');
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Encerrar recorrência' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(chamadas(fetchMock)).toContain(`POST ${ROTAS_RECORRENCIAS.encerrar('r-a')}`);
  });

  it('mostra "Carregando" enquanto a lista não chega', async () => {
    backendRecorrencias({
      extras: { [ROTAS_RECORRENCIAS.recorrencias]: () => new Promise<Response>(() => {}) },
    });
    renderComApp(<App />, { rota: '/recorrencias' });

    const texto = await screen.findByText('Carregando recorrências…');
    expect(texto.parentElement).toHaveAttribute('role', 'status');
  });

  it('mostra erro com "Tentar de novo" quando a lista não carrega', async () => {
    backendRecorrencias({
      extras: { [ROTAS_RECORRENCIAS.recorrencias]: () => erroJson(500, 'Erro interno') },
    });
    renderComApp(<App />, { rota: '/recorrencias' });

    const erro = await screen.findByRole('alert');
    expect(erro).toHaveTextContent('Não foi possível carregar as recorrências');
    expect(within(erro).getByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });

  it('sem recorrências, convida a criar a primeira', async () => {
    backendRecorrencias({ contas: [nubank] });
    renderComApp(<App />, { rota: '/recorrencias' });

    expect(await screen.findByText('Você ainda não tem recorrências.')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Criar a primeira recorrência' })).toHaveAttribute(
      'href',
      '/recorrencias/nova',
    );
  });

  it('sem nenhuma conta, convida a criar a primeira conta', async () => {
    backendRecorrencias();
    renderComApp(<App />, { rota: '/recorrencias' });

    expect(await screen.findByRole('link', { name: 'Criar a primeira conta' })).toHaveAttribute(
      'href',
      '/contas/nova',
    );
    expect(screen.queryByText('Você ainda não tem recorrências.')).not.toBeInTheDocument();
  });

  it('com recorrências, um erro nas contas não esconde a lista', async () => {
    backendRecorrencias({
      ativas: [aluguel],
      extras: { [ROTAS_CONTAS.contas]: () => erroJson(500, 'Erro interno') },
    });
    renderComApp(<App />, { rota: '/recorrencias' });

    expect(await screen.findByRole('list', { name: 'Recorrências' })).toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('sem recorrências e só com investimento, convida a criar outra conta', async () => {
    backendRecorrencias({ contas: [contaFalsa({ nome: 'CDB', tipo: 'INVESTIMENTO' })] });
    renderComApp(<App />, { rota: '/recorrencias' });

    expect(await screen.findByText(/Conta de investimento não serve/)).toBeInTheDocument();
    expect(
      screen.queryByRole('link', { name: 'Criar a primeira recorrência' }),
    ).not.toBeInTheDocument();
  });
});
