import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CONTAS, ROTAS_INVESTIMENTOS, ROTAS_LANCAMENTOS } from '@/api/rotas';
import { backendContas, porMetodo, urlExtrato } from '@/features/conta/test/backendContas';
import { contaFalsa, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import { erroJson } from '@/test/backendFalso';
import { mesAtual, somarMeses } from '@/lib/mes';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const mes = mesAtual();
const nubank = contaFalsa({ id: 'c-1', nome: 'Nubank', saldoAtual: '4100.00' });

describe('ExtratoConta', () => {
  it('o card de saldo mostra a conta do saldo informado até o saldo atual', async () => {
    backendContas({
      contas: [
        contaFalsa({
          saldoInformado: '2000.00',
          dataReferencia: '2026-12-21',
          saldoAtual: '350.00',
        }),
      ],
      extratos: { [urlExtrato('c-1', mes)]: [] },
    });
    renderComApp(<App />, { rota: '/contas/c-1' });

    const explicacao = await screen.findByTestId('explicacao-saldo');
    expect(explicacao).toHaveTextContent(
      'R$ 2.000,00 informados em 21/12/2026 − R$ 1.650,00 em lançamentos depois disso = R$ 350,00',
    );
  });

  it('mostra o saldo atual, o saldo inicial, os lançamentos e as transferências do mês', async () => {
    backendContas({
      contas: [nubank],
      extratos: {
        [urlExtrato('c-1', mes)]: [
          lancamentoFalso({
            id: 'l-0',
            tipo: 'SALDO_INICIAL',
            valor: '100.00',
            descricao: 'Saldo inicial',
          }),
          lancamentoFalso({ id: 'l-1', descricao: 'Salário', valor: '4000.00' }),
          lancamentoFalso({ id: 'l-2', tipo: 'DESPESA', descricao: null, valor: '-120.50' }),
          lancamentoFalso({
            id: 'l-3',
            tipo: 'TRANSFERENCIA',
            descricao: 'Reserva',
            valor: '-300.00',
          }),
        ],
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1' });

    expect(await screen.findByRole('heading', { name: 'Nubank' })).toBeInTheDocument();
    expect(screen.getByTestId('saldo-atual')).toHaveTextContent('R$ 4.100,00');

    const lista = await screen.findByRole('group', { name: 'Lançamentos do mês' });
    const linhas = within(lista).getAllByRole('listitem');
    expect(linhas).toHaveLength(4);
    // Fora dos dias, com a data na linha
    const inicial = within(lista).getByRole('list', { name: 'Saldo inicial' });
    expect(inicial).toHaveTextContent('05/12/2026');
    // Como no app do banco: o mais novo no topo, e o saldo inicial, ponto de partida, no fim
    expect(linhas[0]).toHaveTextContent('Transferência enviada');
    expect(linhas[1]).toHaveTextContent('Despesa');
    expect(linhas[1]).toHaveTextContent('-R$ 120,50');
    expect(linhas[2]).toHaveTextContent('Salário');
    expect(linhas[3]).toHaveTextContent('Saldo inicial');
  });

  it('a transferência diz a outra conta: "para" na origem e "de" no destino', async () => {
    backendContas({
      contas: [nubank],
      extratos: {
        [urlExtrato('c-1', mes)]: [
          lancamentoFalso({
            id: 'l-5',
            tipo: 'TRANSFERENCIA',
            descricao: null,
            valor: '-300.00',
            transferenciaId: 't-1',
            outraConta: { id: 'c-2', nome: 'Inter' },
          }),
          lancamentoFalso({
            id: 'l-6',
            tipo: 'TRANSFERENCIA',
            descricao: 'Reembolso',
            valor: '50.00',
            transferenciaId: 't-2',
            outraConta: { id: 'c-3', nome: 'Poupança antiga' },
          }),
        ],
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1' });

    const lista = await screen.findByRole('group', { name: 'Lançamentos do mês' });
    const [recebida, enviada] = within(lista).getAllByRole('listitem');
    // O título já diz a direção: embaixo fica só o tipo, sem repetir
    expect(within(enviada).getAllByText(/Transferência para Inter/)).toHaveLength(1);
    expect(within(enviada).getByText(/^Transferência$/)).toBeInTheDocument();
    expect(within(recebida).getByText('Reembolso')).toBeInTheDocument();
    expect(recebida).toHaveTextContent('Transferência de Poupança antiga');
    // Neutras, com o sinal do lado em que o dinheiro foi
    expect(within(enviada).getByText(/^-R\$\s300,00$/)).not.toHaveClass('text-erro');
    expect(within(recebida).getByText(/^\+R\$\s50,00$/)).not.toHaveClass('text-sucesso');
  });

  it('busca o extrato do mês escolhido no cabeçalho', async () => {
    const anterior = somarMeses(mes, -1);
    backendContas({
      contas: [nubank],
      extratos: {
        [urlExtrato('c-1', mes)]: [],
        [urlExtrato('c-1', anterior)]: [lancamentoFalso({ descricao: 'Aluguel' })],
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1' });

    expect(await screen.findByText(/Nenhum lançamento em/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
    expect(await screen.findByText('Aluguel')).toBeInTheDocument();
  });

  it('mostra erro do extrato com "Tentar de novo"', async () => {
    backendContas({
      contas: [nubank],
      extras: { [urlExtrato('c-1', mes)]: () => erroJson(500, 'Erro interno') },
    });
    renderComApp(<App />, { rota: '/contas/c-1' });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível carregar o extrato',
    );
  });

  it('conta que não está na lista (de outro usuário ou arquivada) aparece como não encontrada', async () => {
    backendContas({ contas: [nubank] });
    renderComApp(<App />, { rota: '/contas/outra' });

    expect(await screen.findByText(/Conta não encontrada/)).toBeInTheDocument();
  });
});

describe('ExtratoConta: categoria', () => {
  it('receita e despesa mostram a categoria ou "Sem categoria"; transferência e saldo inicial não', async () => {
    backendContas({
      contas: [nubank],
      extratos: {
        [urlExtrato('c-1', mes)]: [
          lancamentoFalso({
            id: 'l-0',
            tipo: 'SALDO_INICIAL',
            valor: '100.00',
            descricao: 'Saldo inicial',
            data: '2026-12-01',
          }),
          lancamentoFalso({
            id: 'l-1',
            tipo: 'DESPESA',
            descricao: 'Feira',
            valor: '-50.00',
            data: '2026-12-05',
            categoria: { id: 'cat-m', nome: 'Mercado' },
          }),
          lancamentoFalso({
            id: 'l-2',
            descricao: 'Freela',
            valor: '300.00',
            data: '2026-12-06',
          }),
          lancamentoFalso({
            id: 'l-3',
            tipo: 'TRANSFERENCIA',
            descricao: 'Reserva',
            valor: '-30.00',
            data: '2026-12-07',
            transferenciaId: 't-1',
            outraConta: { id: 'c-2', nome: 'Inter' },
          }),
        ],
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1' });

    const lista = await screen.findByRole('group', { name: 'Lançamentos do mês' });
    const [transferencia, freela, feira, saldoInicial] = within(lista).getAllByRole('listitem');
    expect(feira).toHaveTextContent('Despesa · Mercado');
    expect(freela).toHaveTextContent('Receita · Sem categoria');
    expect(saldoInicial).toHaveTextContent('01/12/2026');
    expect(saldoInicial).not.toHaveTextContent('· Saldo inicial');
    expect(saldoInicial).not.toHaveTextContent('categoria');
    expect(transferencia).toHaveTextContent('Transferência para Inter');
    expect(transferencia).not.toHaveTextContent('Sem categoria');
  });
});

describe('ExtratoConta: título e cores', () => {
  it('sem descrição, a categoria vira o título; a receita é verde e a transferência, neutra', async () => {
    backendContas({
      contas: [nubank],
      extratos: {
        [urlExtrato('c-1', mes)]: [
          lancamentoFalso({
            id: 'l-1',
            tipo: 'DESPESA',
            descricao: null,
            valor: '-40.00',
            categoria: { id: 'cat-a', nome: 'Alimentação' },
          }),
          lancamentoFalso({ id: 'l-2', descricao: 'Freela', valor: '300.00' }),
          lancamentoFalso({
            id: 'l-3',
            tipo: 'TRANSFERENCIA',
            descricao: null,
            valor: '-30.00',
            transferenciaId: 't-1',
            outraConta: { id: 'c-2', nome: 'Inter' },
          }),
        ],
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1' });

    const lista = await screen.findByRole('group', { name: 'Lançamentos do mês' });
    const [transferencia, freela, alimentacao] = within(lista).getAllByRole('listitem');
    expect(within(alimentacao).getByText('Alimentação', { selector: 'div' })).toBeInTheDocument();
    // A categoria já é o título: não se repete na linha de baixo
    expect(alimentacao).not.toHaveTextContent('Despesa · Alimentação');
    expect(within(alimentacao).getByText(/-R\$\s40,00/)).toHaveClass('text-erro');
    expect(within(freela).getByText(/^\+R\$\s300,00$/)).toHaveClass('text-sucesso');
    const valorTransferencia = within(transferencia).getByText(/-R\$\s30,00/);
    expect(valorTransferencia).not.toHaveClass('text-erro');
    expect(valorTransferencia).not.toHaveClass('text-sucesso');
  });
});

describe('ExtratoConta: saldo inicial', () => {
  const CALCULADO = 'Calculado para bater com os R$ 1.000,00 que você informou em 19/12/2026.';
  const NEGATIVO = 'Está negativo porque os lançamentos de antes dessa data somam mais';

  async function linhaDoSaldoInicial(valor: string, saldoInformado = '1000.00') {
    const conta = contaFalsa({ ...nubank, saldoInformado, dataReferencia: '2026-12-19' });
    backendContas({
      contas: [conta],
      extratos: {
        [urlExtrato('c-1', mes)]: [
          lancamentoFalso({ id: 'l-0', tipo: 'SALDO_INICIAL', valor, descricao: 'Saldo inicial' }),
          lancamentoFalso({ id: 'l-1', tipo: 'DESPESA', descricao: 'Feira', valor: '-50.00' }),
        ],
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1' });
    const lista = await screen.findByRole('group', { name: 'Lançamentos do mês' });
    return within(lista).getAllByRole('listitem');
  }

  it('positivo: só diz de onde vem o valor', async () => {
    const [, saldoInicial] = await linhaDoSaldoInicial('100.00');
    expect(saldoInicial).toHaveTextContent(CALCULADO);
    expect(saldoInicial).not.toHaveTextContent(NEGATIVO);
  });

  it('negativo com saldo informado positivo ou zero: explica o negativo, sem vermelho', async () => {
    const [, saldoInicial] = await linhaDoSaldoInicial('-4000.00');
    expect(saldoInicial).toHaveTextContent(CALCULADO);
    expect(saldoInicial).toHaveTextContent(NEGATIVO);
    const valor = within(saldoInicial).getByText(/-R\$\s4\.000,00/);
    expect(valor).not.toHaveClass('text-erro');
  });

  it('negativo com saldo informado zero também explica o negativo', async () => {
    const [, saldoInicial] = await linhaDoSaldoInicial('-10.00', '0.00');
    expect(saldoInicial).toHaveTextContent(NEGATIVO);
  });

  it('negativo com saldo informado negativo (cheque especial): só o primeiro texto', async () => {
    const [, saldoInicial] = await linhaDoSaldoInicial('-500.00', '-300.00');
    expect(saldoInicial).toHaveTextContent('Calculado para bater com os -R$ 300,00');
    expect(saldoInicial).not.toHaveTextContent(NEGATIVO);
  });

  it('ao lado do saldo inicial negativo, a despesa continua em vermelho', async () => {
    const [feira] = await linhaDoSaldoInicial('-4000.00');
    expect(within(feira).getByText(/-R\$\s50,00/)).toHaveClass('text-erro');
  });
});

describe('ExtratoConta: editar e excluir', () => {
  const linhas = [
    lancamentoFalso({ id: 'l-0', tipo: 'SALDO_INICIAL', valor: '100.00', descricao: null }),
    lancamentoFalso({ id: 'l-1', descricao: 'Salário', valor: '4000.00', data: '2026-12-05' }),
    lancamentoFalso({
      id: 'l-3',
      tipo: 'TRANSFERENCIA',
      descricao: 'Reserva',
      valor: '-300.00',
      transferenciaId: 't-1',
      outraConta: { id: 'c-2', nome: 'Inter' },
    }),
  ];

  /** Guarda tudo o que apareceu na tela, para conferir que um texto nunca piscou. */
  function textosVistos() {
    const vistos = new Set<string>();
    const observador = new MutationObserver(() => vistos.add(document.body.textContent ?? ''));
    observador.observe(document.body, { childList: true, subtree: true, characterData: true });
    return { viuAlgumaVez: (texto: RegExp) => [...vistos].some((t) => texto.test(t)) };
  }

  function backend(extras = {}) {
    let contas = [nubank];
    const metodos: string[] = [];
    const registrar = (resposta: () => Response) => (init?: RequestInit) => {
      metodos.push(init?.method ?? 'GET');
      return resposta();
    };
    const fake = backendContas({
      extratos: { [urlExtrato('c-1', mes)]: linhas },
      extras: {
        [ROTAS_CONTAS.contas]: () => Response.json(contas),
        [ROTAS_CONTAS.conta('c-1')]: porMetodo({
          DELETE: registrar(() => {
            contas = [];
            return new Response(null, { status: 204 });
          }),
        }),
        [ROTAS_LANCAMENTOS.lancamento('l-1')]: porMetodo({
          DELETE: registrar(() => new Response(null, { status: 204 })),
        }),
        [ROTAS_LANCAMENTOS.transferencia('t-1')]: porMetodo({
          DELETE: registrar(() => new Response(null, { status: 204 })),
        }),
        ...extras,
      },
    });
    return { ...fake, metodos, tirarConta: () => (contas = []) };
  }

  const abrir = async () => {
    renderComApp(<App />, { rota: '/contas/c-1' });
    return screen.findByRole('group', { name: 'Lançamentos do mês' });
  };

  it('cada linha tem editar e excluir, menos o saldo inicial', async () => {
    backend();
    const lista = await abrir();
    const [transferencia, salario, saldoInicial] = within(lista).getAllByRole('listitem');

    expect(within(saldoInicial).queryByRole('link')).not.toBeInTheDocument();
    expect(within(saldoInicial).queryByRole('button')).not.toBeInTheDocument();
    expect(within(salario).getByRole('link', { name: 'Editar Salário' })).toHaveAttribute(
      'href',
      `/contas/c-1/lancamentos/l-1/editar?mes=${mes}`,
    );
    expect(within(salario).getByRole('button', { name: 'Excluir Salário' })).toBeInTheDocument();
    expect(within(transferencia).getByRole('link', { name: 'Editar Reserva' })).toHaveAttribute(
      'href',
      `/contas/c-1/transferencias/t-1/editar?mes=${mes}`,
    );
    expect(transferencia).toHaveTextContent('para Inter');
  });

  it('exclui um lançamento depois de confirmar, mostrando o que vai sair', async () => {
    const { fetchMock } = backend();
    const lista = await abrir();
    await userEvent.click(within(lista).getByRole('button', { name: 'Excluir Salário' }));

    const dialogo = screen.getByRole('dialog', { name: 'Excluir lançamento' });
    expect(dialogo).toHaveTextContent('Salário');
    expect(dialogo).toHaveTextContent('R$ 4.000,00');
    expect(dialogo).toHaveTextContent('05/12/2026');
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Excluir' }));

    await waitFor(() => expect(dialogo).not.toBeInTheDocument());
    expect(screen.getByText('Lançamento excluído.')).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: /^Extrato de / })).toHaveFocus();
    expect(fetchMock).toHaveBeenCalledWith(
      ROTAS_LANCAMENTOS.lancamento('l-1'),
      expect.objectContaining({ method: 'DELETE' }),
    );
  });

  it('excluir transferência avisa que sai das duas contas', async () => {
    const { fetchMock } = backend();
    const lista = await abrir();
    await userEvent.click(within(lista).getByRole('button', { name: 'Excluir Reserva' }));

    const dialogo = screen.getByRole('dialog', { name: 'Excluir transferência' });
    expect(dialogo).toHaveTextContent('sai das duas contas: desta e de Inter');
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Excluir' }));

    await waitFor(() => expect(dialogo).not.toBeInTheDocument());
    expect(fetchMock).toHaveBeenCalledWith(
      ROTAS_LANCAMENTOS.transferencia('t-1'),
      expect.objectContaining({ method: 'DELETE' }),
    );
  });

  it('erro ao excluir aparece no diálogo', async () => {
    backend({
      [ROTAS_LANCAMENTOS.lancamento('l-1')]: porMetodo({
        DELETE: () => erroJson(422, 'A conta está arquivada.'),
      }),
    });
    const lista = await abrir();
    await userEvent.click(within(lista).getByRole('button', { name: 'Excluir Salário' }));
    const dialogo = screen.getByRole('dialog', { name: 'Excluir lançamento' });
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Excluir' }));

    expect(await within(dialogo).findByRole('alert')).toHaveTextContent('A conta está arquivada.');
  });

  it('o cabeçalho leva para editar a conta', async () => {
    backend();
    await abrir();
    expect(screen.getByRole('link', { name: 'Editar' })).toHaveAttribute(
      'href',
      '/contas/c-1/editar',
    );
  });

  it('exclui conta sem histórico e vai para Contas sem piscar "Conta não encontrada"', async () => {
    const { metodos } = backend();
    await abrir();
    const tela = textosVistos();
    await userEvent.click(screen.getByRole('button', { name: 'Excluir' }));
    const dialogo = screen.getByRole('dialog', { name: 'Excluir conta' });
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Excluir conta' }));

    expect(await screen.findByRole('heading', { name: 'Contas' })).toBeInTheDocument();
    expect(metodos).toEqual(['DELETE']);
    expect(screen.getByText('Conta Nubank excluída.')).toBeInTheDocument();
    expect(tela.viuAlgumaVez(/Conta não encontrada/)).toBe(false);
  });

  it('arquiva direto pelo cabeçalho, sem passar por "Excluir"', async () => {
    const arquivar = vi.fn();
    const { tirarConta } = backend({
      [ROTAS_CONTAS.arquivar('c-1')]: porMetodo({
        POST: () => {
          arquivar();
          tirarConta();
          return Response.json({ ...nubank, arquivada: true });
        },
      }),
    });
    await abrir();
    await userEvent.click(screen.getByRole('button', { name: 'Arquivar' }));

    const dialogo = screen.getByRole('dialog', { name: 'Arquivar conta' });
    expect(dialogo).not.toHaveTextContent('não pode ser excluída');
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Arquivar conta' }));

    expect(await screen.findByText('Conta Nubank arquivada.')).toBeInTheDocument();
    expect(arquivar).toHaveBeenCalledOnce();
  });

  it.each([
    'A conta é usada por uma recorrência e não pode ser excluída: arquive a conta.',
    'A conta é usada por um cartão e não pode ser excluída: arquive a conta.',
  ])('exclusão recusada mostra o motivo da API: %s', async (motivo) => {
    backend({ [ROTAS_CONTAS.conta('c-1')]: porMetodo({ DELETE: () => erroJson(422, motivo) }) });
    await abrir();
    await userEvent.click(screen.getByRole('button', { name: 'Excluir' }));
    expect(screen.getByRole('dialog', { name: 'Excluir conta' })).toHaveTextContent(
      'não é usada por cartão ou recorrência. Se ela já foi usada, arquive.',
    );
    await userEvent.click(screen.getByRole('button', { name: 'Excluir conta' }));

    const dialogo = await screen.findByRole('dialog', { name: 'Arquivar conta' });
    expect(dialogo).toHaveTextContent(motivo);
    expect(dialogo).not.toHaveTextContent('tem lançamentos');
  });

  it('conta com lançamentos não é excluída: oferece arquivar, com o aviso', async () => {
    const arquivar = vi.fn();
    const { tirarConta } = backend({
      [ROTAS_CONTAS.conta('c-1')]: porMetodo({
        DELETE: () =>
          erroJson(422, 'A conta tem lançamentos e não pode ser excluída: arquive a conta.'),
      }),
      [ROTAS_CONTAS.arquivar('c-1')]: porMetodo({
        POST: () => {
          arquivar();
          tirarConta();
          return Response.json({ ...nubank, arquivada: true });
        },
      }),
    });
    await abrir();
    const tela = textosVistos();
    await userEvent.click(screen.getByRole('button', { name: 'Excluir' }));
    await userEvent.click(screen.getByRole('button', { name: 'Excluir conta' }));

    const dialogo = await screen.findByRole('dialog', { name: 'Arquivar conta' });
    expect(dialogo).toHaveTextContent('A conta tem lançamentos e não pode ser excluída');
    expect(dialogo).toHaveTextContent('sai da lista de contas e do saldo disponível');
    expect(dialogo).toHaveTextContent('não poderão mais ser alterados');
    expect(dialogo).toHaveTextContent('Ela fica em Contas › Contas arquivadas');
    expect(within(dialogo).queryByRole('alert')).not.toBeInTheDocument();
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Arquivar conta' }));

    expect(await screen.findByRole('heading', { name: 'Contas' })).toBeInTheDocument();
    expect(arquivar).toHaveBeenCalledOnce();
    expect(screen.getByText('Conta Nubank arquivada.')).toBeInTheDocument();
    expect(tela.viuAlgumaVez(/Conta não encontrada/)).toBe(false);
  });
});

describe('ExtratoConta: conta arquivada', () => {
  const antiga = contaFalsa({ id: 'c-9', nome: 'Antiga', arquivada: true, saldoAtual: '42.10' });
  const linhas = [
    lancamentoFalso({ id: 'l-0', contaId: 'c-9', tipo: 'SALDO_INICIAL', valor: '50.00' }),
    lancamentoFalso({ id: 'l-1', contaId: 'c-9', descricao: 'Mercado', valor: '-7.90' }),
  ];

  function backend(desarquivar = () => new Response(null, { status: 204 })) {
    let ativas = [nubank];
    let arquivadas = [antiga];
    const fake = backendContas({
      extratos: { [urlExtrato('c-9', mes)]: linhas },
      extras: {
        // Depois de desarquivar, a lista de ativas chega depois da de arquivadas, como pode
        // acontecer na rede: por um instante a conta não está em nenhuma das duas respostas.
        [ROTAS_CONTAS.contas]: async () => {
          const lista = ativas;
          if (lista.length > 1) await new Promise((r) => setTimeout(r, 50));
          return Response.json(lista);
        },
        [ROTAS_CONTAS.arquivadas]: () => Response.json(arquivadas),
        [ROTAS_CONTAS.desarquivar('c-9')]: porMetodo({
          POST: () => {
            const resposta = desarquivar();
            if (resposta.ok) {
              ativas = [nubank, { ...antiga, arquivada: false }];
              arquivadas = [];
            }
            return resposta;
          },
        }),
      },
    });
    return fake;
  }

  const abrir = async () => {
    renderComApp(<App />, { rota: '/contas/c-9' });
    return screen.findByRole('group', { name: 'Lançamentos do mês' });
  };

  it('abre o extrato só para consulta, sem nenhuma ação de mudar', async () => {
    backend();
    const lista = await abrir();

    expect(screen.getByRole('heading', { name: 'Antiga' })).toBeInTheDocument();
    expect(screen.getByTestId('saldo-atual')).toHaveTextContent('R$ 42,10');
    expect(screen.getByRole('note')).toHaveTextContent('Conta arquivada: só para consulta.');
    expect(within(lista).getAllByRole('listitem')).toHaveLength(2);
    expect(within(lista).queryByRole('link')).not.toBeInTheDocument();
    expect(within(lista).queryByRole('button')).not.toBeInTheDocument();
    // O menu tem um "Novo lançamento" geral; aqui importa o da conta
    const naTela = within(screen.getByRole('main'));
    for (const acao of ['Novo lançamento', 'Transferir', 'Editar', 'Corrigir saldo de hoje']) {
      expect(naTela.queryByRole('link', { name: acao })).not.toBeInTheDocument();
    }
    expect(screen.queryByRole('button', { name: 'Excluir' })).not.toBeInTheDocument();
  });

  it('desarquiva, volta às ações e sugere conferir o saldo', async () => {
    const { fetchMock } = backend();
    await abrir();
    const tela = { viuNaoEncontrada: false };
    const observador = new MutationObserver(() => {
      if (/Conta não encontrada/.test(document.body.textContent ?? ''))
        tela.viuNaoEncontrada = true;
    });
    observador.observe(document.body, { childList: true, subtree: true, characterData: true });

    await userEvent.click(screen.getByRole('button', { name: 'Desarquivar' }));

    const aviso = await within(screen.getByRole('main')).findByRole('status');
    expect(aviso).toHaveTextContent('Conta desarquivada.');
    expect(within(aviso).getByRole('link', { name: 'confira o saldo de hoje' })).toHaveAttribute(
      'href',
      '/contas/c-9/saldo-hoje',
    );
    expect(
      await within(screen.getByRole('main')).findByRole('link', { name: 'Novo lançamento' }),
    ).toBeInTheDocument();
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledWith(
      ROTAS_CONTAS.desarquivar('c-9'),
      expect.objectContaining({ method: 'POST' }),
    );
    observador.disconnect();
    expect(tela.viuNaoEncontrada).toBe(false);
  });

  it('mostra o erro ao desarquivar', async () => {
    backend(() => erroJson(422, 'A conta já está ativa.'));
    await abrir();

    await userEvent.click(screen.getByRole('button', { name: 'Desarquivar' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('A conta já está ativa.');
    expect(screen.getByRole('note')).toBeInTheDocument();
  });

  it('conta que não está em nenhuma das listas aparece como não encontrada', async () => {
    backend();
    renderComApp(<App />, { rota: '/contas/outra' });

    expect(await screen.findByText('Conta não encontrada.')).toBeInTheDocument();
  });
});

describe('CorrigirSaldo', () => {
  it('envia o novo saldo de hoje e volta para o extrato', async () => {
    const { corpos } = backendContas({
      contas: [nubank],
      extratos: { [urlExtrato('c-1', mes)]: [] },
      extras: {
        [ROTAS_CONTAS.saldoHoje('c-1')]: porMetodo({
          GET: () => Response.json({ quantidade: 0, total: '0.00' }),
          PUT: () => Response.json({ ...nubank, saldoAtual: '4250.75' }),
        }),
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1/saldo-hoje' });

    await userEvent.type(await screen.findByLabelText('Quanto tem nessa conta hoje?'), '4.250,75');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar saldo de hoje' }));

    expect(await screen.findByRole('heading', { name: 'Nubank' })).toBeInTheDocument();
    expect(corpos[ROTAS_CONTAS.saldoHoje('c-1')]).toEqual({ saldoDeHoje: '4250.75' });
  });
});

describe('aplicação e resgate no extrato', () => {
  const linha = (dados: Partial<ReturnType<typeof lancamentoFalso>>) =>
    lancamentoFalso({
      tipo: 'TRANSFERENCIA',
      transferenciaId: 't-1',
      data: `${mes}-01`,
      descricao: null,
      outraConta: { id: 'p-1', nome: 'CDB' },
      produtoId: 'p-1',
      ...dados,
    });
  const aplicacao = linha({ valor: '-500.00', natureza: 'INVESTIMENTO', descricao: 'Bônus' });
  const resgate = linha({ valor: '200.00', natureza: 'RESGATE' });

  async function abrir(lancamento: typeof aplicacao, extras = {}) {
    const backend = backendContas({
      contas: [nubank],
      extratos: { [urlExtrato('c-1', mes)]: [lancamento] },
      extras,
    });
    renderComApp(<App />, { rota: '/contas/c-1' });
    await screen.findByRole('group', { name: 'Lançamentos do mês' });
    return backend;
  }

  it('edita a aplicação ali mesmo, com a descrição, pela rota do produto', async () => {
    const rota = ROTAS_INVESTIMENTOS.movimentacao('p-1', 't-1');
    const { corpos } = await abrir(aplicacao, { [rota]: () => Response.json({}) });

    await userEvent.click(screen.getByRole('button', { name: 'Editar Bônus' }));
    const dialogo = within(screen.getByRole('dialog', { name: 'Editar aplicação' }));
    expect(dialogo.getByLabelText('Valor')).toHaveValue('500,00');
    const descricao = dialogo.getByLabelText('Descrição (opcional)');
    await userEvent.clear(descricao);
    await userEvent.type(descricao, 'Décimo terceiro');
    await userEvent.click(dialogo.getByRole('button', { name: 'Salvar' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(corpos[rota]).toMatchObject({
      valor: '500.00',
      data: `${mes}-01`,
      descricao: 'Décimo terceiro',
    });
  });

  it('exclui o resgate pela rota do produto', async () => {
    const rota = ROTAS_INVESTIMENTOS.movimentacao('p-1', 't-1');
    const { fetchMock } = await abrir(resgate, {
      [rota]: () => new Response(null, { status: 204 }),
    });

    expect(screen.getByText('Resgate ← CDB')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Excluir Resgate ← CDB' }));
    const dialogo = within(screen.getByRole('dialog', { name: 'Excluir resgate' }));
    await userEvent.click(dialogo.getByRole('button', { name: 'Excluir' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(
      fetchMock.mock.calls.some(([url, init]) => url === rota && init?.method === 'DELETE'),
    ).toBe(true);
  });

  it('o endereço antigo de editar leva ao produto', async () => {
    backendContas({
      contas: [nubank],
      extratos: { [urlExtrato('c-1', mes)]: [aplicacao] },
    });
    renderComApp(<App />, { rota: `/contas/c-1/transferencias/t-1/editar?mes=${mes}` });

    expect(await screen.findByRole('link', { name: 'Ver o produto' })).toHaveAttribute(
      'href',
      '/investimentos/p-1',
    );
    expect(screen.queryByLabelText('Valor')).not.toBeInTheDocument();
  });
});
