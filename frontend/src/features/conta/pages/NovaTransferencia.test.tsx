import { fireEvent, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_LANCAMENTOS } from '@/api/rotas';
import { backendContas, porMetodo, urlExtrato } from '@/features/conta/test/backendContas';
import { contaFalsa, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import { DATA_FUTURA } from '@/lib/esquemasDeCampo';
import { AVISO_LANCAMENTO_ANTERIOR } from '@/lib/referenciaDaConta';
import { hojeIso } from '@/lib/datas';
import { formatarData } from '@/lib/formatadores';
import { mesAtual } from '@/lib/mes';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const hoje = hojeIso();
const nubank = contaFalsa({ id: 'c-1', nome: 'Nubank', dataReferencia: hoje });
const reserva = contaFalsa({
  id: 'c-2',
  nome: 'Reserva',
  tipo: 'INVESTIMENTO',
  produto: 'CDB',
  dataReferencia: hoje,
});

describe('NovaTransferencia', () => {
  it('transfere da conta atual para a outra, com valor positivo', async () => {
    const { corpos } = backendContas({
      contas: [nubank, reserva],
      extratos: { [urlExtrato('c-1', mesAtual())]: [] },
      extras: {
        [ROTAS_LANCAMENTOS.transferencias]: porMetodo({
          POST: () =>
            Response.json(
              {
                transferenciaId: 't-1',
                saida: lancamentoFalso({ id: 'l-1', tipo: 'TRANSFERENCIA', valor: '-300.00' }),
                entrada: lancamentoFalso({
                  id: 'l-2',
                  contaId: 'c-2',
                  tipo: 'TRANSFERENCIA',
                  valor: '300.00',
                }),
              },
              { status: 201 },
            ),
        }),
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1/transferencias/nova' });

    expect(await screen.findByLabelText('Sai de')).toHaveValue('c-1');
    expect(screen.getByLabelText('Vai para')).toHaveValue('c-2');
    await userEvent.type(screen.getByLabelText('Valor'), '300');
    await userEvent.click(screen.getByRole('button', { name: 'Transferir' }));

    expect(await screen.findByRole('heading', { name: 'Nubank' })).toBeInTheDocument();
    // De conta comum para investimento, como o extrato vai mostrar
    expect(screen.getAllByText('Investimento salvo.')).toHaveLength(1);
    expect(corpos[ROTAS_LANCAMENTOS.transferencias]).toEqual({
      contaOrigemId: 'c-1',
      contaDestinoId: 'c-2',
      valor: '300.00',
      data: hoje,
      descricao: null,
      incluidoNoSaldoDaOrigem: false,
      incluidoNoSaldoDoDestino: false,
    });
  });

  it('não deixa transferir para a mesma conta', async () => {
    const { fetchMock } = backendContas({ contas: [nubank, reserva] });
    renderComApp(<App />, { rota: '/contas/c-1/transferencias/nova' });

    await userEvent.selectOptions(await screen.findByLabelText('Vai para'), 'c-1');
    await userEvent.type(screen.getByLabelText('Valor'), '10');
    await userEvent.click(screen.getByRole('button', { name: 'Transferir' }));

    expect(
      await screen.findByText('Escolha uma conta de destino diferente da origem.'),
    ).toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'POST')).toBe(false);
  });

  it('avisa quando a data é anterior à referência', async () => {
    backendContas({ contas: [nubank, reserva] });
    renderComApp(<App />, { rota: '/contas/c-1/transferencias/nova' });

    fireEvent.change(await screen.findByLabelText('Data'), { target: { value: '2020-01-05' } });

    expect(await screen.findByRole('note')).toHaveTextContent(AVISO_LANCAMENTO_ANTERIOR);
  });

  it('o campo de data não oferece dia depois de hoje', async () => {
    backendContas({ contas: [nubank, reserva] });
    renderComApp(<App />, { rota: '/contas/c-1/transferencias/nova' });

    expect(await screen.findByLabelText('Data')).toHaveAttribute('max', hoje);
  });

  it('data depois de hoje mostra o erro e não envia', async () => {
    const { fetchMock } = backendContas({ contas: [nubank, reserva] });
    renderComApp(<App />, { rota: '/contas/c-1/transferencias/nova' });

    await userEvent.type(await screen.findByLabelText('Valor'), '10');
    fireEvent.change(screen.getByLabelText('Data'), { target: { value: '2999-01-01' } });
    await userEvent.click(screen.getByRole('button', { name: 'Transferir' }));

    expect(await screen.findByText(DATA_FUTURA)).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Cadastrar recorrência' })).not.toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'POST')).toBe(false);
  });

  it('com uma conta só, explica que precisa de outra', async () => {
    backendContas({ contas: [nubank] });
    renderComApp(<App />, { rota: '/contas/c-1/transferencias/nova' });

    expect(
      await screen.findByText('Para transferir, você precisa de pelo menos duas contas.'),
    ).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Criar outra conta' })).toHaveAttribute(
      'href',
      '/contas/nova',
    );
  });
});

describe('NovaTransferencia: aviso de saldo', () => {
  it('olha a conta de origem, e trocar a origem refaz a conta', async () => {
    backendContas({ contas: [nubank, { ...reserva, saldoAtual: '9000.00' }] });
    renderComApp(<App />, { rota: '/contas/c-1/transferencias/nova' });

    await userEvent.type(await screen.findByLabelText('Valor'), '5000');
    expect(screen.getByRole('note')).toHaveTextContent(
      /A conta Nubank tem R\$\s4\.100,00\. Depois disso, ela fica com -R\$\s900,00\./,
    );
    expect(screen.getByRole('button', { name: 'Transferir' })).toBeEnabled();

    await userEvent.selectOptions(screen.getByLabelText('Sai de'), 'c-2');
    await userEvent.selectOptions(screen.getByLabelText('Vai para'), 'c-1');
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
  });
});

describe('NovaTransferencia: "já estava no saldo?"', () => {
  const antiga = contaFalsa({ id: 'c-3', nome: 'Antiga', dataReferencia: '2020-01-01' });
  const saiu = (nome: string) =>
    `Esse valor já tinha saído do saldo de ${nome} que você informou em ${formatarData(hoje)}?`;
  const entrou = (nome: string) =>
    `Esse valor já tinha entrado no saldo de ${nome} que você informou em ${formatarData(hoje)}?`;
  const resposta = (pergunta: string, rotulo: string) =>
    within(screen.getByRole('group', { name: pergunta })).getByRole('radio', { name: rotulo });
  const perguntas = () => screen.queryAllByRole('group', { name: /já tinha/ });

  async function abrir(contas = [nubank, reserva, antiga]) {
    const linha = lancamentoFalso({ tipo: 'TRANSFERENCIA' });
    const falso = backendContas({
      contas,
      extratos: { [urlExtrato('c-1', mesAtual())]: [] },
      extras: {
        [ROTAS_LANCAMENTOS.transferencias]: porMetodo({
          POST: () =>
            Response.json(
              { transferenciaId: 't-1', saida: linha, entrada: linha },
              { status: 201 },
            ),
        }),
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1/transferencias/nova' });
    await screen.findByLabelText('Valor');
    return falso;
  }

  it('pergunta por conta, começa em "Não" e envia cada resposta', async () => {
    const { corpos } = await abrir([nubank, reserva]);
    expect(resposta(saiu('Nubank'), 'Não')).toBeChecked();
    expect(resposta(entrou('Reserva'), 'Não')).toBeChecked();

    await userEvent.click(resposta(entrou('Reserva'), 'Sim'));
    await userEvent.type(screen.getByLabelText('Valor'), '200');
    await userEvent.click(screen.getByRole('button', { name: 'Transferir' }));

    await screen.findByRole('heading', { name: 'Nubank' });
    expect(corpos[ROTAS_LANCAMENTOS.transferencias]).toMatchObject({
      incluidoNoSaldoDaOrigem: false,
      incluidoNoSaldoDoDestino: true,
    });
  });

  it('trocar a conta refaz só a pergunta dela', async () => {
    await abrir();
    await userEvent.selectOptions(screen.getByLabelText('Vai para'), 'c-2');
    await userEvent.click(resposta(saiu('Nubank'), 'Sim'));
    await userEvent.click(resposta(entrou('Reserva'), 'Sim'));

    await userEvent.selectOptions(screen.getByLabelText('Vai para'), 'c-3');
    expect(perguntas()).toHaveLength(1);
    await userEvent.selectOptions(screen.getByLabelText('Vai para'), 'c-2');

    expect(resposta(saiu('Nubank'), 'Sim')).toBeChecked();
    expect(resposta(entrou('Reserva'), 'Não')).toBeChecked();
  });

  it('trocar a data some com as perguntas e refaz as respostas', async () => {
    await abrir([nubank, reserva]);
    await userEvent.click(resposta(saiu('Nubank'), 'Sim'));

    fireEvent.change(screen.getByLabelText('Data'), { target: { value: '2020-01-05' } });
    expect(perguntas()).toHaveLength(0);
    fireEvent.change(screen.getByLabelText('Data'), { target: { value: hoje } });

    expect(resposta(saiu('Nubank'), 'Não')).toBeChecked();
  });

  it('a mesma conta nas duas pontas não é perguntada', async () => {
    await abrir([nubank, reserva]);
    await userEvent.selectOptions(screen.getByLabelText('Vai para'), 'c-1');
    expect(perguntas()).toHaveLength(0);
  });

  it('valor que já tinha saído do saldo não gera aviso', async () => {
    await abrir([nubank, reserva]);
    await userEvent.type(screen.getByLabelText('Valor'), '5000');
    expect(screen.getByRole('note')).toBeInTheDocument();
    await userEvent.click(resposta(saiu('Nubank'), 'Sim'));
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
  });
});
