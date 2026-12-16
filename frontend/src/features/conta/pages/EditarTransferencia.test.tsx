import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_LANCAMENTOS } from '@/api/rotas';
import { backendContas, porMetodo, urlExtrato } from '@/features/conta/test/backendContas';
import { contaFalsa, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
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
