import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_LANCAMENTOS } from '@/api/rotas';
import { backendContas, porMetodo, urlExtrato } from '@/features/conta/test/backendContas';
import { contaFalsa, itemDoMesFalso, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import { hojeIso } from '@/lib/datas';
import { mesAtual } from '@/lib/mes';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const hoje = hojeIso();
const mes = mesAtual();
const nubank = contaFalsa({ id: 'c-1', nome: 'Nubank', dataReferencia: '2020-01-01' });
const inter = contaFalsa({ id: 'c-2', nome: 'Inter', dataReferencia: '2020-01-01' });

const linha = (valor: string, outra = { id: 'c-2', nome: 'Inter' }) =>
  lancamentoFalso({
    id: 'l-5',
    tipo: 'TRANSFERENCIA',
    valor,
    data: hoje,
    descricao: 'Reserva',
    transferenciaId: 't-1',
    outraConta: outra,
  });

function backend({
  contas = [nubank, inter],
  linhas = [linha('-300.00')],
  put = () =>
    Response.json({ transferenciaId: 't-1', saida: linha('-300.00'), entrada: linha('300.00') }),
}: {
  contas?: ReturnType<typeof contaFalsa>[];
  linhas?: ReturnType<typeof lancamentoFalso>[];
  put?: () => Response;
} = {}) {
  return backendContas({
    contas,
    extratos: { [urlExtrato('c-1', mes)]: linhas },
    extras: { [ROTAS_LANCAMENTOS.transferencia('t-1')]: porMetodo({ PUT: put }) },
  });
}

const abrir = async () => {
  renderComApp(<App />, { rota: `/contas/c-1/transferencias/t-1/editar?mes=${mes}` });
  return screen.findByLabelText('Valor');
};

const contaDe = (rotulo: string) => screen.getByText(rotulo).nextElementSibling;

describe('EditarTransferencia', () => {
  it('mostra de onde sai e para onde vai, com o nome da outra conta', async () => {
    backend();
    expect(await abrir()).toHaveValue('300,00');
    expect(contaDe('Sai de')).toHaveTextContent('Nubank');
    expect(contaDe('Vai para')).toHaveTextContent('Inter');
  });

  it('na conta que recebeu, inverte as pontas', async () => {
    backend({ linhas: [linha('300.00')] });
    await abrir();
    expect(contaDe('Sai de')).toHaveTextContent('Inter');
    expect(contaDe('Vai para')).toHaveTextContent('Nubank');
  });

  it('envia valor positivo, data e descrição e volta para o extrato', async () => {
    const { corpos } = backend();
    const valor = await abrir();
    await userEvent.clear(valor);
    await userEvent.type(valor, '450');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    expect(await screen.findByRole('heading', { name: 'Nubank' })).toBeInTheDocument();
    expect(screen.getByText('Transferência alterada.')).toBeInTheDocument();
    expect(corpos[ROTAS_LANCAMENTOS.transferencia('t-1')]).toEqual({
      valor: '450.00',
      data: hoje,
      descricao: 'Reserva',
    });
  });

  it('outra conta arquivada: mostra o nome e o erro do backend ao salvar', async () => {
    backend({
      contas: [nubank],
      linhas: [linha('-300.00', { id: 'c-9', nome: 'Poupança antiga' })],
      put: () => erroJson(422, 'A conta Poupança antiga está arquivada.'),
    });
    await abrir();
    expect(contaDe('Vai para')).toHaveTextContent('Poupança antiga');

    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'A conta Poupança antiga está arquivada.',
    );
  });

  it('transferência que não está no extrato aparece como não encontrada', async () => {
    backend({ linhas: [] });
    renderComApp(<App />, { rota: `/contas/c-1/transferencias/t-1/editar?mes=${mes}` });
    expect(await screen.findByText(/Transferência não encontrada/)).toBeInTheDocument();
  });
});

describe('EditarTransferencia aberta pela tela Lançamentos', () => {
  async function abrirPelaTelaLancamentos() {
    backendContas({
      contas: [nubank, inter],
      extratos: { [urlExtrato('c-1', mes)]: [linha('-300.00')] },
      doMes: {
        [mes]: [
          itemDoMesFalso({
            id: 'l-5',
            transferenciaId: 't-1',
            tipo: 'TRANSFERENCIA',
            valor: '300.00',
            data: hoje,
            descricao: 'Reserva',
            contaDestino: { id: 'c-2', nome: 'Inter', arquivada: false },
          }),
        ],
      },
      extras: {
        [ROTAS_LANCAMENTOS.transferencia('t-1')]: porMetodo({
          PUT: () =>
            Response.json({
              transferenciaId: 't-1',
              saida: linha('-300.00'),
              entrada: linha('300.00'),
            }),
        }),
      },
    });
    renderComApp(<App />, { rota: '/lancamentos' });
    await userEvent.click(await screen.findByRole('link', { name: 'Editar Reserva' }));
    await screen.findByLabelText('Valor');
  }

  it('salvar volta para Lançamentos, não para o extrato', async () => {
    await abrirPelaTelaLancamentos();
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    expect(await screen.findByRole('heading', { name: 'Lançamentos' })).toBeInTheDocument();
  });

  it('"Voltar" leva para Lançamentos', async () => {
    await abrirPelaTelaLancamentos();
    expect(screen.getByRole('link', { name: '← Voltar' })).toHaveAttribute('href', '/lancamentos');
  });
});

describe('EditarTransferencia: aviso de saldo', () => {
  const trocarValor = async (campo: HTMLElement, texto: string) => {
    await userEvent.clear(campo);
    await userEvent.type(campo, texto);
  };

  it.each([
    ['origem', '-300.00', [{ ...nubank, saldoAtual: '50.00' }, inter], 'Nubank'],
    ['destino', '300.00', [nubank, { ...inter, saldoAtual: '50.00' }], 'Inter'],
  ])('aberta pela conta de %s, desconta o valor antigo da origem', async (...caso) => {
    const [, valorDaLinha, contas, origem] = caso;
    backend({ contas, linhas: [linha(valorDaLinha)] });
    const valor = await abrir();
    await trocarValor(valor, '350');
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
    await trocarValor(valor, '360');
    expect(screen.getByRole('note')).toHaveTextContent(
      new RegExp(`a conta ${origem} fica com -R\\$\\s10,00`),
    );
  });

  it('pelo destino, sem saber se a saída já estava no saldo da origem, não avisa', async () => {
    const contas = [nubank, { ...inter, saldoAtual: '50.00', dataReferencia: hoje }];
    backend({ contas, linhas: [linha('300.00')] });
    await trocarValor(await abrir(), '9000');
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
  });
});
