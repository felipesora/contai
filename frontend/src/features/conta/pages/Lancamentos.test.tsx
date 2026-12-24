import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CATEGORIAS, ROTAS_INVESTIMENTOS, ROTAS_LANCAMENTOS } from '@/api/rotas';
import type { LancamentoDoMes } from '@/features/conta/api/contas';
import { backendContas, porMetodo } from '@/features/conta/test/backendContas';
import { urlExtrato } from '@/features/conta/test/backendContas';
import { contaFalsa, itemDoMesFalso, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import { hojeIso } from '@/lib/datas';
import { erroJson } from '@/test/backendFalso';
import { formatarMes, mesAtual, somarMeses } from '@/lib/mes';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const mes = mesAtual();
const dataDoMes = `${mes}-05`;
const inter = { id: 'c-2', nome: 'Inter', arquivada: false };
const tesouro = { id: 'c-3', nome: 'Tesouro', arquivada: false };
const antiga = { id: 'c-9', nome: 'Antiga', arquivada: true };

const salario = itemDoMesFalso({
  id: 'l-1',
  data: dataDoMes,
  descricao: 'Salário',
  valor: '4000.00',
  categoria: { id: 'cat-1', nome: 'Trabalho' },
});
const mercado = itemDoMesFalso({
  id: 'l-2',
  tipo: 'DESPESA',
  data: dataDoMes,
  descricao: null,
  valor: '-120.50',
});
const reserva = itemDoMesFalso({
  id: 'l-3',
  transferenciaId: 't-1',
  tipo: 'TRANSFERENCIA',
  data: dataDoMes,
  descricao: 'Reserva',
  valor: '300.00',
  contaDestino: inter,
});
const aporte = itemDoMesFalso({
  id: 'l-4',
  transferenciaId: 't-2',
  tipo: 'TRANSFERENCIA',
  natureza: 'INVESTIMENTO',
  produtoId: tesouro.id,
  data: dataDoMes,
  descricao: null,
  valor: '500.00',
  contaDestino: tesouro,
});
const daArquivada = itemDoMesFalso({
  id: 'l-5',
  tipo: 'DESPESA',
  data: dataDoMes,
  descricao: 'Anuidade',
  valor: '-10.00',
  conta: antiga,
});

async function lista() {
  return screen.findByRole('group', { name: 'Lançamentos do mês' });
}

describe('Lancamentos', () => {
  it('lista receita, despesa, transferência e investimento de todas as contas, com conta e categoria', async () => {
    backendContas({
      contas: [contaFalsa()],
      categorias: [{ id: 'cat-1', nome: 'Trabalho', tipo: 'RECEITA', arquivada: false }],
      doMes: { [mes]: [salario, mercado, reserva, aporte] },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    expect(await screen.findByRole('heading', { name: 'Lançamentos' })).toBeInTheDocument();
    const [receita, despesa, transferencia, investimento] = within(await lista()).getAllByRole(
      'listitem',
    );

    expect(receita).toHaveTextContent('Salário');
    expect(receita).toHaveTextContent('Nubank');
    // A categoria é uma etiqueta: o seletor só aparece ao clicar
    expect(
      await within(receita).findByRole('button', { name: /^Categoria de Salário:/ }),
    ).toHaveTextContent('Trabalho');
    expect(within(receita).queryByRole('combobox')).not.toBeInTheDocument();
    // Receita verde e com "+"
    expect(within(receita).getByText('+R$ 4.000,00')).toHaveClass('text-sucesso');

    expect(despesa).toHaveTextContent('Despesa');
    expect(
      within(despesa).getByRole('button', { name: /^Categoria de Despesa:/ }),
    ).toHaveTextContent('Sem categoria');
    expect(within(despesa).getByText('-R$ 120,50')).toHaveClass('text-erro');

    expect(transferencia).toHaveTextContent('Reserva');
    expect(transferencia).toHaveTextContent('Nubank → Inter');
    const valorTransferencia = within(transferencia).getByText('R$ 300,00');
    expect(valorTransferencia).not.toHaveClass('text-erro');
    expect(transferencia).not.toHaveTextContent('-R$');
    expect(transferencia).not.toHaveTextContent('+R$');
    expect(transferencia).not.toHaveTextContent('categoria');

    expect(investimento).toHaveTextContent('Investimento');
    expect(investimento).toHaveTextContent('Nubank → Tesouro');
  });

  it('a volta do investimento é resgate na linha, no ícone e no diálogo de excluir', async () => {
    backendContas({
      contas: [contaFalsa()],
      doMes: {
        [mes]: [{ ...aporte, natureza: 'RESGATE', conta: tesouro, contaDestino: aporte.conta }],
      },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    const linha = within(await lista()).getByRole('listitem');
    expect(within(linha).getByText('Resgate')).toBeInTheDocument();
    expect(linha).toHaveTextContent('Tesouro → Nubank');
    // O mesmo ícone do extrato
    expect(linha.querySelector('.bg-cat-rendimentos')).toBeInTheDocument();

    await userEvent.click(within(linha).getByRole('button', { name: 'Excluir Resgate' }));
    expect(screen.getByRole('dialog', { name: 'Excluir resgate' })).toHaveTextContent(
      `O resgate sai de ${tesouro.nome} e da conta ${aporte.conta.nome}`,
    );
  });

  it('edita a aplicação ali mesmo, e a tela vai para o mês da data nova', async () => {
    const rota = ROTAS_INVESTIMENTOS.movimentacao(tesouro.id, 't-2');
    const anterior = somarMeses(mes, -1);
    const { corpos } = backendContas({
      contas: [contaFalsa({ dataReferencia: '2020-01-01' })],
      doMes: { [mes]: [aporte], [anterior]: [{ ...aporte, data: `${anterior}-10` }] },
      extras: { [rota]: () => Response.json({}) },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    await userEvent.click(
      within(await lista()).getByRole('button', { name: 'Editar Investimento' }),
    );
    const dialogo = within(screen.getByRole('dialog', { name: 'Editar aplicação' }));
    fireEvent.change(dialogo.getByLabelText('Data'), { target: { value: `${anterior}-10` } });
    await userEvent.click(dialogo.getByRole('button', { name: 'Salvar' }));

    expect((await screen.findAllByText(formatarMes(anterior))).length).toBeGreaterThan(0);
    expect(corpos[rota]).toMatchObject({ valor: '500.00', data: `${anterior}-10` });
    await waitFor(() =>
      expect(screen.getByRole('heading', { name: 'Lançamentos do mês' })).toHaveFocus(),
    );
  });

  it('agrupa por dia, do mais novo para o mais antigo, sem repetir a data na linha', async () => {
    // No relógio falso, só a data: os timers de verdade continuam
    vi.useFakeTimers({ toFake: ['Date'], now: new Date('2027-01-02T12:00:00-03:00') });
    try {
      const em = (id: string, data: string) => itemDoMesFalso({ id, data, descricao: id });
      backendContas({
        contas: [contaFalsa()],
        doMes: {
          '2027-01': [
            em('Pão', '2027-01-02'),
            em('Leite', '2027-01-02'),
            em('Café', '2027-01-01'),
            em('Uva', '2026-12-31'),
          ],
        },
      });
      renderComApp(<App />, { rota: '/lancamentos' });

      const grupos = within(await lista()).getAllByRole('list');
      expect(grupos).toHaveLength(3);
      const [hoje, ontem, antes] = grupos;
      expect(hoje).toHaveAccessibleName('Hoje');
      expect(within(hoje).getAllByRole('listitem')).toHaveLength(2);
      expect(ontem).toHaveAccessibleName('Ontem');
      expect(antes).toHaveAccessibleName('Quinta, 31 de dezembro de 2026');
      expect(antes).toHaveTextContent('Uva');
      expect(antes).not.toHaveTextContent('31/12/2026');
    } finally {
      vi.useRealTimers();
    }
  });

  it('os totais somam só receitas e despesas: transferência e investimento ficam fora', async () => {
    backendContas({
      contas: [contaFalsa()],
      doMes: { [mes]: [salario, mercado, reserva, aporte, daArquivada] },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    await lista();
    expect(screen.getByTestId('total-receitas')).toHaveTextContent('R$ 4.000,00');
    expect(within(screen.getByTestId('total-despesas')).getByText('-R$ 130,50')).toHaveClass(
      'text-erro',
    );
    expect(screen.getByTestId('total-diferenca')).toHaveTextContent('R$ 3.869,50');
  });

  it('sem despesa no mês, o total "Despesas" zerado não fica vermelho', async () => {
    backendContas({ contas: [contaFalsa()], doMes: { [mes]: [salario] } });
    renderComApp(<App />, { rota: '/lancamentos' });

    await lista();
    expect(within(screen.getByTestId('total-despesas')).getByText('R$ 0,00')).not.toHaveClass(
      'text-erro',
    );
  });

  it('item de conta arquivada aparece com selo e sem editar nem excluir', async () => {
    const paraArquivada = itemDoMesFalso({
      ...reserva,
      id: 'l-6',
      transferenciaId: 't-3',
      descricao: 'Para a antiga',
      contaDestino: antiga,
    });
    backendContas({
      contas: [contaFalsa()],
      doMes: { [mes]: [salario, daArquivada, paraArquivada] },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    const [ativa, arquivada, transferencia] = within(await lista()).getAllByRole('listitem');
    expect(within(ativa).queryByText('Arquivada')).not.toBeInTheDocument();
    expect(within(ativa).getByRole('link', { name: 'Editar Salário' })).toBeInTheDocument();
    expect(within(ativa).getByRole('button', { name: 'Excluir Salário' })).toBeInTheDocument();

    for (const linha of [arquivada, transferencia]) {
      expect(within(linha).getByText('Arquivada')).toBeInTheDocument();
      expect(within(linha).queryByRole('link')).not.toBeInTheDocument();
      expect(within(linha).queryByRole('button')).not.toBeInTheDocument();
    }
  });

  it('editar leva à tela de edição do lançamento ou da transferência, no mês do item', async () => {
    backendContas({ contas: [contaFalsa()], doMes: { [mes]: [salario, reserva] } });
    renderComApp(<App />, { rota: '/lancamentos' });

    const linhas = await lista();
    expect(within(linhas).getByRole('link', { name: 'Editar Salário' })).toHaveAttribute(
      'href',
      `/contas/c-1/lancamentos/l-1/editar?mes=${mes}`,
    );
    expect(within(linhas).getByRole('link', { name: 'Editar Reserva' })).toHaveAttribute(
      'href',
      `/contas/c-1/transferencias/t-1/editar?mes=${mes}`,
    );
  });

  it('busca os lançamentos do mês escolhido no cabeçalho', async () => {
    const anterior = somarMeses(mes, -1);
    backendContas({
      contas: [contaFalsa()],
      doMes: {
        [mes]: [],
        [anterior]: [itemDoMesFalso({ descricao: 'Aluguel', data: `${anterior}-10` })],
      },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    expect(
      await screen.findByText(`Nenhum lançamento em ${formatarMes(mes)}.`),
    ).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
    expect(await screen.findByText('Aluguel')).toBeInTheDocument();
  });

  it('o mês da URL, vindo do painel, vira o mês do topo e os filtros continuam', async () => {
    const anterior = somarMeses(mes, -1);
    backendContas({
      contas: [contaFalsa()],
      doMes: {
        [mes]: [itemDoMesFalso({ descricao: 'Deste mês', tipo: 'DESPESA', valor: '-5.00' })],
        [anterior]: [
          itemDoMesFalso({
            descricao: 'Aluguel',
            tipo: 'DESPESA',
            valor: '-900.00',
            data: `${anterior}-10`,
          }),
          itemDoMesFalso({ id: 'l-9', descricao: 'Salário', data: `${anterior}-05` }),
        ],
      },
    });
    renderComApp(<App />, { rota: `/lancamentos?mes=${anterior}&tipo=DESPESA` });

    expect(await screen.findByText('Aluguel')).toBeInTheDocument();
    expect(screen.queryByText('Salário')).not.toBeInTheDocument();
    expect(screen.queryByText('Deste mês')).not.toBeInTheDocument();
    expect(screen.getByRole('radio', { name: 'Despesa' })).toBeChecked();
    expect(screen.getAllByText(formatarMes(anterior), { exact: false }).length).toBeGreaterThan(0);
  });

  it('excluir um lançamento pede confirmação, chama a API e atualiza a lista', async () => {
    let itens: LancamentoDoMes[] = [salario, mercado];
    const { fetchMock } = backendContas({
      contas: [contaFalsa()],
      extras: {
        [ROTAS_LANCAMENTOS.doMes(mes)]: () => Response.json(itens),
        [ROTAS_LANCAMENTOS.lancamento('l-1')]: porMetodo({
          DELETE: () => {
            itens = [mercado];
            return new Response(null, { status: 204 });
          },
        }),
      },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    await userEvent.click(within(await lista()).getByRole('button', { name: 'Excluir Salário' }));
    const dialogo = screen.getByRole('dialog', { name: 'Excluir lançamento' });
    expect(dialogo).toHaveTextContent('Salário');
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Excluir' }));

    await waitFor(() => expect(screen.queryByText('Salário')).not.toBeInTheDocument());
    expect(fetchMock).toHaveBeenCalledWith(
      ROTAS_LANCAMENTOS.lancamento('l-1'),
      expect.objectContaining({ method: 'DELETE' }),
    );
    expect(screen.getByTestId('total-receitas')).toHaveTextContent('R$ 0,00');
    // A linha saiu com o botão: o foco vai para o título da lista, e não para o começo da página
    expect(screen.getByRole('heading', { name: 'Lançamentos do mês' })).toHaveFocus();
    expect(screen.getByText('Lançamento excluído.')).toBeInTheDocument();
  });

  it('excluir o último lançamento do mês leva o foco para o título, com a lista vazia', async () => {
    let itens: LancamentoDoMes[] = [salario];
    backendContas({
      contas: [contaFalsa()],
      extras: {
        [ROTAS_LANCAMENTOS.doMes(mes)]: () => Response.json(itens),
        [ROTAS_LANCAMENTOS.lancamento('l-1')]: () => {
          itens = [];
          return new Response(null, { status: 204 });
        },
      },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    await userEvent.click(within(await lista()).getByRole('button', { name: 'Excluir Salário' }));
    await userEvent.click(
      within(screen.getByRole('dialog')).getByRole('button', { name: 'Excluir' }),
    );

    expect(
      await screen.findByText(`Nenhum lançamento em ${formatarMes(mes)}.`),
    ).toBeInTheDocument();
    await waitFor(() =>
      expect(screen.getByRole('heading', { name: 'Lançamentos do mês' })).toHaveFocus(),
    );
  });

  it('excluir uma transferência avisa das duas contas e apaga a transferência inteira', async () => {
    let itens: LancamentoDoMes[] = [salario, reserva];
    const { fetchMock } = backendContas({
      contas: [contaFalsa()],
      extras: {
        [ROTAS_LANCAMENTOS.doMes(mes)]: () => Response.json(itens),
        [ROTAS_LANCAMENTOS.transferencia('t-1')]: porMetodo({
          DELETE: () => {
            itens = [salario];
            return new Response(null, { status: 204 });
          },
        }),
      },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    await userEvent.click(within(await lista()).getByRole('button', { name: 'Excluir Reserva' }));
    const dialogo = screen.getByRole('dialog', { name: 'Excluir transferência' });
    expect(dialogo).toHaveTextContent('A transferência sai das duas contas: Nubank e Inter.');
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Excluir' }));

    await waitFor(() => expect(screen.queryByText('Reserva')).not.toBeInTheDocument());
    // A linha saiu com o botão: o foco vai para o título da lista, e não para o começo da página
    expect(screen.getByRole('heading', { name: 'Lançamentos do mês' })).toHaveFocus();
    expect(screen.getByText('Transferência excluída.')).toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledWith(
      ROTAS_LANCAMENTOS.transferencia('t-1'),
      expect.objectContaining({ method: 'DELETE' }),
    );
  });

  it('mostra "Carregando" enquanto a lista não chega', async () => {
    backendContas({
      contas: [contaFalsa()],
      extras: { [ROTAS_LANCAMENTOS.doMes(mes)]: () => new Promise<Response>(() => {}) },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    expect(await screen.findByText('Carregando lançamentos…')).toBeInTheDocument();
  });

  it('mostra o erro com "Tentar de novo"', async () => {
    backendContas({
      contas: [contaFalsa()],
      extras: { [ROTAS_LANCAMENTOS.doMes(mes)]: () => erroJson(500, 'Erro interno') },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    const alerta = await screen.findByRole('alert');
    expect(alerta).toHaveTextContent('Não foi possível carregar os lançamentos');
    expect(within(alerta).getByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });

  it('sem nenhuma conta, convida a criar a primeira', async () => {
    backendContas({ contas: [], doMes: { [mes]: [] } });
    renderComApp(<App />, { rota: '/lancamentos' });

    expect(await screen.findByText(/Você ainda não tem contas/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Criar a primeira conta' })).toHaveAttribute(
      'href',
      '/contas/nova',
    );
  });
});

describe('Lancamentos com filtros', () => {
  const hoje = hojeIso();
  const nubankConta = contaFalsa({ id: 'c-1', nome: 'Nubank', dataReferencia: '2020-01-01' });
  const interConta = contaFalsa({ id: 'c-2', nome: 'Inter', dataReferencia: '2020-01-01' });
  const categorias = [
    { id: 'cat-m', nome: 'Mercado', tipo: 'DESPESA' as const, arquivada: false },
    { id: 'cat-t', nome: 'Trabalho', tipo: 'RECEITA' as const, arquivada: false },
  ];
  const doMesComFiltros = [
    itemDoMesFalso({
      id: 'l-1',
      data: hoje,
      descricao: 'Salário',
      valor: '4000.00',
      categoria: { id: 'cat-t', nome: 'Trabalho' },
    }),
    itemDoMesFalso({
      id: 'l-2',
      tipo: 'DESPESA',
      data: hoje,
      descricao: 'Feira da Saúde',
      valor: '-80.00',
      conta: inter,
      categoria: { id: 'cat-m', nome: 'Mercado' },
    }),
    itemDoMesFalso({
      id: 'l-3',
      tipo: 'DESPESA',
      data: hoje,
      descricao: 'Padaria',
      valor: '-20.00',
    }),
    itemDoMesFalso({
      id: 'l-4',
      transferenciaId: 't-1',
      tipo: 'TRANSFERENCIA',
      data: hoje,
      descricao: 'Reserva',
      valor: '300.00',
      contaDestino: inter,
    }),
  ];

  function backend() {
    return backendContas({
      contas: [nubankConta, interConta],
      categorias,
      doMes: { [mes]: doMesComFiltros },
      extratos: {
        [urlExtrato('c-1', mes)]: [
          lancamentoFalso({
            id: 'l-3',
            tipo: 'DESPESA',
            valor: '-20.00',
            data: hoje,
            descricao: 'Padaria',
          }),
        ],
      },
      extras: {
        [ROTAS_LANCAMENTOS.lancamento('l-3')]: porMetodo({
          PUT: () => Response.json(lancamentoFalso({ id: 'l-3' })),
        }),
      },
    });
  }

  const titulos = async () =>
    within(await lista())
      .getAllByRole('listitem')
      .map((linha) => linha.querySelector('p span')?.textContent);

  it('filtrar por uma categoria muda a lista e os totais', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos' });
    await lista();

    expect(screen.getByTestId('total-despesas')).toHaveTextContent('-R$ 100,00');
    await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'Mercado (despesa)');

    expect(await titulos()).toEqual(['Feira da Saúde']);
    expect(screen.getByTestId('total-receitas')).toHaveTextContent('R$ 0,00');
    expect(screen.getByTestId('total-despesas')).toHaveTextContent('-R$ 80,00');
    expect(screen.getByTestId('total-diferenca')).toHaveTextContent('-R$ 80,00');
  });

  it('lê os filtros da URL', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos?conta=c-1&tipo=DESPESA&busca=PADARIA' });

    expect(await titulos()).toEqual(['Padaria']);
    expect(screen.getByLabelText('Conta')).toHaveValue('c-1');
    expect(screen.getByRole('radio', { name: 'Despesa' })).toBeChecked();
    expect(screen.getByLabelText('Buscar na descrição')).toHaveValue('PADARIA');
  });

  it('ignora valor inválido na URL, sem quebrar a tela', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos?tipo=XYZ&conta=nao-existe&categoria=cat-x' });

    expect(await titulos()).toHaveLength(4);
    expect(screen.getByRole('radio', { name: 'Todos' })).toBeChecked();
    expect(screen.getByLabelText('Conta')).toHaveValue('');
    expect(screen.getByLabelText('Categoria')).toHaveValue('');
    expect(screen.queryByRole('button', { name: 'Limpar filtros' })).not.toBeInTheDocument();
  });

  it('"Limpar filtros" só aparece com filtro e volta a mostrar tudo', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos' });
    await lista();
    expect(screen.queryByRole('button', { name: 'Limpar filtros' })).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole('radio', { name: 'Transferência' }));
    expect(await titulos()).toEqual(['Reserva']);
    expect(screen.getByLabelText('Categoria')).toBeDisabled();

    await userEvent.click(screen.getByRole('button', { name: 'Limpar filtros' }));
    expect(await titulos()).toHaveLength(4);
    expect(screen.queryByRole('button', { name: 'Limpar filtros' })).not.toBeInTheDocument();
  });

  it('nenhum resultado: avisa e oferece limpar', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos' });
    await lista();

    await userEvent.type(screen.getByLabelText('Buscar na descrição'), 'nada disso');
    expect(await screen.findByText('Nenhum lançamento com esses filtros.')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Limpar filtros' }));
    expect(await titulos()).toHaveLength(4);
  });

  it('trocar o tipo volta a categoria para "Todas" quando ela perde o sentido', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos?categoria=cat-m' });
    await lista();
    expect(screen.getByLabelText('Categoria')).toHaveValue('cat-m');

    await userEvent.click(screen.getByRole('radio', { name: 'Receita' }));
    expect(screen.getByLabelText('Categoria')).toHaveValue('');
    expect(await titulos()).toEqual(['Salário']);
  });

  it('mudar o filtro ou o mês não rola a página', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos' });
    await lista();
    const main = screen.getByRole('main');
    main.scrollTop = 300;

    await userEvent.click(screen.getByRole('radio', { name: 'Despesa' }));
    expect(await titulos()).toEqual(['Feira da Saúde', 'Padaria']);
    expect(main.scrollTop).toBe(300);

    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
    expect(main.scrollTop).toBe(300);
  });

  // O jsdom não aplica o CSS que esconde o painel: aqui valem o estado do botão e a classe
  it('no celular, o botão "Filtros" começa fechado e conta os filtros escondidos, sem a busca', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos?busca=a&tipo=DESPESA&conta=c-1' });
    await lista();
    const botao = screen.getByRole('button', { name: 'Filtros (2)' });
    const paineis = botao
      .getAttribute('aria-controls')!
      .split(' ')
      .map((id) => document.getElementById(id)!);
    expect(paineis).toHaveLength(2);
    expect(paineis[0]).toContainElement(screen.getByRole('radio', { name: 'Despesa' }));
    expect(paineis[1]).toContainElement(screen.getByLabelText('Conta'));
    expect(paineis[1]).toContainElement(screen.getByLabelText('Categoria'));

    expect(botao).toHaveAttribute('aria-expanded', 'false');
    paineis.forEach((painel) => expect(painel).toHaveClass('max-md:hidden'));
    await userEvent.click(botao);
    expect(botao).toHaveAttribute('aria-expanded', 'true');
    paineis.forEach((painel) => expect(painel).not.toHaveClass('max-md:hidden'));
    await userEvent.click(botao);
    expect(botao).toHaveAttribute('aria-expanded', 'false');

    // Com o painel fechado, ainda dá para limpar
    await userEvent.click(screen.getByRole('button', { name: 'Limpar filtros' }));
    expect(screen.getByRole('button', { name: 'Filtros' })).toBeInTheDocument();
    expect(await titulos()).toHaveLength(4);
  });

  it('o "+" do celular volta para Lançamentos com os filtros', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos?tipo=DESPESA&categoria=sem' });
    await lista();
    const barra = within(screen.getByRole('navigation', { name: 'Menu do celular' }));
    await userEvent.click(barra.getByRole('link', { name: 'Novo lançamento' }));

    expect(await screen.findByRole('link', { name: '← Voltar' })).toHaveAttribute(
      'href',
      '/lancamentos?tipo=DESPESA&categoria=sem',
    );
  });

  it('editar um lançamento e salvar volta para a lista com os filtros', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos?categoria=sem&tipo=DESPESA' });

    await userEvent.click(within(await lista()).getByRole('link', { name: 'Editar Padaria' }));
    await screen.findByLabelText('Valor');
    expect(screen.getByRole('link', { name: '← Voltar' })).toHaveAttribute(
      'href',
      '/lancamentos?tipo=DESPESA&categoria=sem',
    );
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    expect(await screen.findByRole('heading', { name: 'Lançamentos' })).toBeInTheDocument();
    expect(screen.getByText('Lançamento alterado.')).toBeInTheDocument();
    expect(await titulos()).toEqual(['Padaria']);
    expect(screen.getByLabelText('Categoria')).toHaveValue('sem');
    expect(screen.getByRole('radio', { name: 'Despesa' })).toBeChecked();
  });
});

describe('Lancamentos: trocar a categoria na lista', () => {
  const categoriasAtivas = [
    { id: 'cat-m', nome: 'Mercado', tipo: 'DESPESA' as const, arquivada: false },
    { id: 'cat-p', nome: 'Presentes', tipo: 'DESPESA' as const, arquivada: false },
    { id: 'cat-t', nome: 'Trabalho', tipo: 'RECEITA' as const, arquivada: false },
  ];
  const feira = itemDoMesFalso({
    id: 'l-feira',
    tipo: 'DESPESA',
    data: dataDoMes,
    descricao: 'Feira',
    valor: '-80.00',
  });
  const padaria = itemDoMesFalso({
    id: 'l-padaria',
    tipo: 'DESPESA',
    data: dataDoMes,
    descricao: 'Padaria',
    valor: '-20.00',
  });
  // Bicos foi arquivada depois de usada: continua sendo a categoria do lançamento
  const bicos = itemDoMesFalso({
    id: 'l-bicos',
    data: dataDoMes,
    descricao: 'Bico',
    valor: '300.00',
    categoria: { id: 'cat-b', nome: 'Bicos' },
  });

  type Rota = Parameters<typeof porMetodo>[0]['PATCH'];

  /** O PATCH grava a categoria nova, e a lista recarregada já vem com ela. */
  function backend({
    patch = {},
    categorias = () => Response.json(categoriasAtivas),
  }: { patch?: Record<string, Rota>; categorias?: () => Response } = {}) {
    let itens: LancamentoDoMes[] = [feira, padaria, bicos, reserva, aporte, daArquivada];
    const gravar =
      (id: string): Rota =>
      (init) => {
        const { categoriaId } = JSON.parse(String(init?.body)) as { categoriaId: string | null };
        const nome = categoriasAtivas.find((c) => c.id === categoriaId)?.nome ?? '';
        itens = itens.map((item) =>
          item.id === id
            ? { ...item, categoria: categoriaId ? { id: categoriaId, nome } : null }
            : item,
        );
        return Response.json(lancamentoFalso({ id }));
      };
    return backendContas({
      contas: [contaFalsa()],
      extras: {
        [ROTAS_CATEGORIAS.categorias]: categorias,
        [ROTAS_LANCAMENTOS.doMes(mes)]: () => Response.json(itens),
        ...Object.fromEntries(
          ['l-feira', 'l-padaria', 'l-bicos'].map((id) => [
            ROTAS_LANCAMENTOS.categoria(id),
            porMetodo({ PATCH: patch[id] ?? gravar(id) }),
          ]),
        ),
      },
    });
  }

  const etiqueta = (titulo: string) =>
    screen.findByRole('button', { name: new RegExp(`^Categoria de ${titulo}:`) });
  /** Clica na etiqueta e devolve o seletor que aparece no lugar dela. */
  const campo = async (titulo: string) => {
    await userEvent.click(await etiqueta(titulo));
    return screen.findByRole('combobox', { name: `Categoria de ${titulo}` });
  };
  const opcoesDe = async (titulo: string) =>
    within(await campo(titulo))
      .getAllByRole('option')
      .map((o) => o.textContent);

  it('clicar na etiqueta abre o seletor; sair sem escolher volta a etiqueta', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos' });

    const seletor = await campo('Feira');
    expect(seletor).toHaveFocus();
    await userEvent.keyboard('{Escape}');
    expect(await etiqueta('Feira')).toHaveFocus();
    expect(screen.queryByRole('combobox', { name: 'Categoria de Feira' })).not.toBeInTheDocument();
  });

  it('escolher já salva: trocar e tirar a categoria', async () => {
    const { corpos } = backend();
    renderComApp(<App />, { rota: '/lancamentos' });

    await userEvent.selectOptions(await campo('Feira'), 'Mercado');
    await waitFor(async () => expect(await etiqueta('Feira')).toHaveTextContent('Mercado'));
    expect(corpos[ROTAS_LANCAMENTOS.categoria('l-feira')]).toEqual({ categoriaId: 'cat-m' });
    expect(await etiqueta('Feira')).toHaveFocus();

    await userEvent.selectOptions(await campo('Feira'), 'Sem categoria');
    await waitFor(async () => expect(await etiqueta('Feira')).toHaveTextContent('Sem categoria'));
    expect(corpos[ROTAS_LANCAMENTOS.categoria('l-feira')]).toEqual({ categoriaId: null });
  });

  it('só as categorias do mesmo tipo, e a atual arquivada com "(arquivada)"', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos' });

    expect(await opcoesDe('Feira')).toEqual(['Sem categoria', 'Mercado', 'Presentes']);
    expect(await opcoesDe('Bico')).toEqual(['Sem categoria', 'Bicos (arquivada)', 'Trabalho']);
    expect(screen.getByRole('combobox', { name: 'Categoria de Bico' })).toHaveDisplayValue(
      'Bicos (arquivada)',
    );
  });

  it('sem etiqueta de trocar em transferência, investimento e conta arquivada', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos' });
    await etiqueta('Feira');

    const linhas = within(await lista()).getAllByRole('listitem');
    const [, , , transferencia, investimento, arquivada] = linhas;
    for (const linha of [transferencia, investimento, arquivada]) {
      expect(
        within(linha).queryByRole('button', { name: /^Categoria de/ }),
      ).not.toBeInTheDocument();
    }
    expect(arquivada).toHaveTextContent('Sem categoria');
  });

  it('enquanto salva, só a etiqueta daquela linha fica desativada', async () => {
    let responder: (resposta: Response) => void = () => {};
    backend({
      patch: { 'l-feira': () => new Promise<Response>((resolver) => (responder = resolver)) },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    await userEvent.selectOptions(await campo('Feira'), 'Mercado');
    expect(await etiqueta('Feira')).toHaveAttribute('aria-disabled', 'true');
    expect(await etiqueta('Feira')).toHaveTextContent('Salvando…');
    expect(await etiqueta('Padaria')).toHaveAttribute('aria-disabled', 'false');

    responder(Response.json(lancamentoFalso({ id: 'l-feira' })));
    await waitFor(async () =>
      expect(await etiqueta('Feira')).toHaveAttribute('aria-disabled', 'false'),
    );
  });

  it('erro da API volta a categoria anterior e mostra a mensagem na linha', async () => {
    backend({ patch: { 'l-feira': () => erroJson(422, 'A categoria está arquivada.') } });
    renderComApp(<App />, { rota: '/lancamentos' });

    await userEvent.selectOptions(await campo('Feira'), 'Mercado');

    const linha = (await etiqueta('Feira')).closest('li')!;
    expect(await within(linha).findByRole('alert')).toHaveTextContent(
      'Não foi possível trocar a categoria: A categoria está arquivada.',
    );
    await waitFor(async () =>
      expect(await etiqueta('Feira')).toHaveAttribute('aria-disabled', 'false'),
    );
    expect(await etiqueta('Feira')).toHaveTextContent('Sem categoria');
  });

  it('com o filtro "Sem categoria", a linha some, os totais mudam e o foco vai para a próxima', async () => {
    backend();
    renderComApp(<App />, { rota: '/lancamentos?categoria=sem' });

    // Feira, Padaria e a Anuidade da conta arquivada, que fica sem etiqueta
    await etiqueta('Feira');
    expect(screen.getByTestId('total-despesas')).toHaveTextContent('-R$ 110,00');

    await userEvent.selectOptions(await campo('Feira'), 'Mercado');
    await waitFor(() =>
      expect(
        screen.queryByRole('button', { name: /^Categoria de Feira:/ }),
      ).not.toBeInTheDocument(),
    );
    expect(screen.getByTestId('total-despesas')).toHaveTextContent('-R$ 30,00');
    await waitFor(async () => expect(await etiqueta('Padaria')).toHaveFocus());

    // Sem próxima linha com etiqueta, o foco vai para o título da lista
    await userEvent.selectOptions(await campo('Padaria'), 'Presentes');
    await waitFor(() =>
      expect(
        screen.queryByRole('button', { name: /^Categoria de Padaria:/ }),
      ).not.toBeInTheDocument(),
    );
    expect(within(await lista()).getAllByRole('listitem')).toHaveLength(1);
    await waitFor(() =>
      expect(screen.getByRole('heading', { name: 'Lançamentos do mês' })).toHaveFocus(),
    );
  });

  it('se as categorias não carregam, mostra o nome atual como texto e o resto funciona', async () => {
    backend({ categorias: () => erroJson(500, 'Erro interno') });
    renderComApp(<App />, { rota: '/lancamentos' });

    const linhas = within(await lista()).getAllByRole('listitem');
    await waitFor(() => expect(linhas[2]).toHaveTextContent('Bicos'));
    expect(screen.queryByRole('button', { name: /^Categoria de/ })).not.toBeInTheDocument();
    expect(linhas[0]).toHaveTextContent('Sem categoria');
    expect(within(linhas[0]).getByRole('link', { name: 'Editar Feira' })).toBeInTheDocument();
  });

  it('receita e despesa antigas em investimento não se editam, mas se excluem e trocam de categoria', async () => {
    backendContas({
      contas: [contaFalsa()],
      categorias: [{ id: 'cat-1', nome: 'Trabalho', tipo: 'RECEITA', arquivada: false }],
      doMes: { [mes]: [{ ...salario, conta: tesouro, produtoId: tesouro.id }, mercado] },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    const linhas = within(await lista());
    expect(await linhas.findByRole('button', { name: /^Categoria de Salário:/ })).toBeEnabled();
    expect(linhas.getByRole('button', { name: 'Excluir Salário' })).toBeInTheDocument();
    expect(linhas.queryByRole('link', { name: 'Editar Salário' })).not.toBeInTheDocument();
    expect(linhas.getByRole('link', { name: 'Editar Despesa' })).toBeInTheDocument();
  });
});
