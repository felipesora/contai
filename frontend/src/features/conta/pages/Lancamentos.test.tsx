import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_LANCAMENTOS } from '@/api/rotas';
import type { LancamentoDoMes } from '@/features/conta/api/contas';
import { backendContas, porMetodo } from '@/features/conta/test/backendContas';
import { contaFalsa, itemDoMesFalso } from '@/features/conta/test/dadosFalsos';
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
  investimento: true,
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
  return screen.findByRole('list', { name: 'Lançamentos do mês' });
}

describe('Lancamentos', () => {
  it('lista receita, despesa, transferência e investimento de todas as contas, com conta e categoria', async () => {
    backendContas({
      contas: [contaFalsa()],
      doMes: { [mes]: [salario, mercado, reserva, aporte] },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    expect(await screen.findByRole('heading', { name: 'Lançamentos' })).toBeInTheDocument();
    const [receita, despesa, transferencia, investimento] = within(await lista()).getAllByRole(
      'listitem',
    );

    expect(receita).toHaveTextContent('Salário');
    expect(receita).toHaveTextContent('Nubank · Trabalho');
    expect(receita).toHaveTextContent('R$ 4.000,00');

    expect(despesa).toHaveTextContent('Despesa');
    expect(despesa).toHaveTextContent('Nubank · Sem categoria');
    expect(despesa).toHaveTextContent('-R$ 120,50');

    expect(transferencia).toHaveTextContent('Reserva');
    expect(transferencia).toHaveTextContent('Nubank → Inter');
    const valorTransferencia = within(transferencia).getByText('R$ 300,00');
    expect(valorTransferencia).not.toHaveClass('text-erro');
    expect(transferencia).not.toHaveTextContent('-R$');
    expect(transferencia).not.toHaveTextContent('categoria');

    expect(investimento).toHaveTextContent('Investimento');
    expect(investimento).toHaveTextContent('Nubank → Tesouro');
  });

  it('os totais somam só receitas e despesas: transferência e investimento ficam fora', async () => {
    backendContas({
      contas: [contaFalsa()],
      doMes: { [mes]: [salario, mercado, reserva, aporte, daArquivada] },
    });
    renderComApp(<App />, { rota: '/lancamentos' });

    await lista();
    expect(screen.getByTestId('total-receitas')).toHaveTextContent('R$ 4.000,00');
    expect(screen.getByTestId('total-despesas')).toHaveTextContent('-R$ 130,50');
    expect(screen.getByTestId('total-diferenca')).toHaveTextContent('R$ 3.869,50');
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
