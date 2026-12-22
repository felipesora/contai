import { fireEvent, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_LANCAMENTOS } from '@/api/rotas';
import { backendContas, porMetodo, urlExtrato } from '@/features/conta/test/backendContas';
import { contaFalsa, itemDoMesFalso, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import type { Lancamento } from '@/features/conta/api/contas';
import { hojeIso } from '@/lib/datas';
import { mesAtual } from '@/lib/mes';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const hoje = hojeIso();
const mes = mesAtual();
const nubank = contaFalsa({ id: 'c-1', nome: 'Nubank', dataReferencia: '2020-01-01' });
const inter = contaFalsa({ id: 'c-2', nome: 'Inter', dataReferencia: '2020-01-01' });

const linha = (
  valor: string,
  outra = { id: 'c-2', nome: 'Inter' },
  dados: Partial<Lancamento> = {},
) =>
  lancamentoFalso({
    id: 'l-5',
    tipo: 'TRANSFERENCIA',
    valor,
    data: hoje,
    descricao: 'Reserva',
    transferenciaId: 't-1',
    outraConta: outra,
    ...dados,
  });

/** A linha da mesma transferência no extrato da Inter. */
const linhaDaInter = (valor: string, dados: Partial<Lancamento> = {}) =>
  linha(valor, { id: 'c-1', nome: 'Nubank' }, { id: 'l-6', contaId: 'c-2', ...dados });

function backend({
  contas = [nubank, inter],
  linhas = [linha('-300.00')],
  daInter = [linhaDaInter('300.00')],
  put = () =>
    Response.json({ transferenciaId: 't-1', saida: linha('-300.00'), entrada: linha('300.00') }),
}: {
  contas?: ReturnType<typeof contaFalsa>[];
  linhas?: Lancamento[];
  daInter?: Lancamento[];
  put?: () => Response;
} = {}) {
  return backendContas({
    contas,
    extratos: { [urlExtrato('c-1', mes)]: linhas, [urlExtrato('c-2', mes)]: daInter },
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
    backend({ linhas: [linha('300.00')], daInter: [linhaDaInter('-300.00')] });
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
      extratos: {
        [urlExtrato('c-1', mes)]: [linha('-300.00')],
        [urlExtrato('c-2', mes)]: [linhaDaInter('300.00')],
      },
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
    const daInter = [linhaDaInter(valorDaLinha === '300.00' ? '-300.00' : '300.00')];
    backend({ contas, linhas: [linha(valorDaLinha)], daInter });
    const valor = await abrir();
    await trocarValor(valor, '350');
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
    await trocarValor(valor, '360');
    expect(screen.getByRole('note')).toHaveTextContent(
      new RegExp(`a conta ${origem} fica com -R\\$\\s10,00`),
    );
  });

  it('pelo destino, usa a resposta gravada na origem', async () => {
    const contas = [nubank, { ...inter, saldoAtual: '50.00', dataReferencia: hoje }];
    backend({
      contas,
      linhas: [linha('300.00')],
      daInter: [linhaDaInter('-300.00', { incluidoNoSaldoInicial: true })],
    });
    await trocarValor(await abrir(), '9000');
    expect(screen.queryByRole('note')).not.toBeInTheDocument();

    await userEvent.click(screen.getByRole('radio', { name: 'Não' }));
    expect(screen.getByRole('note')).toHaveTextContent(/a conta Inter fica com -R\$\s8\.950,00/);
  });
});

describe('EditarTransferencia: "já estava no saldo?"', () => {
  const contas = [
    { ...nubank, dataReferencia: hoje },
    { ...inter, dataReferencia: hoje },
  ];
  const resposta = (pergunta: RegExp, rotulo: string) =>
    within(screen.getByRole('group', { name: pergunta })).getByRole('radio', { name: rotulo });
  const salvar = async () => {
    await userEvent.click(screen.getByRole('button', { name: 'Salvar alterações' }));
    await screen.findByRole('heading', { name: 'Nubank' });
  };
  const url = ROTAS_LANCAMENTOS.transferencia('t-1');

  it.each([
    ['origem', '-300.00', '300.00', /saído do saldo de Nubank/, /entrado no saldo de Inter/],
    ['destino', '300.00', '-300.00', /entrado no saldo de Nubank/, /saído do saldo de Inter/],
  ])('aberta pela conta de %s, mostra a gravada de cada conta', async (...caso) => {
    const [, naNubank, naInter, daNubank, daInter] = caso;
    const { corpos } = backend({
      contas,
      linhas: [linha(naNubank)],
      daInter: [linhaDaInter(naInter, { incluidoNoSaldoInicial: true })],
    });
    await abrir();
    expect(resposta(daNubank, 'Não')).toBeChecked();
    expect(resposta(daInter, 'Sim')).toBeChecked();

    // Sem mudança, nenhuma resposta vai: a API mantém as gravadas
    await salvar();
    expect(corpos[url]).toEqual({ valor: '300.00', data: hoje, descricao: 'Reserva' });
  });

  it('envia só a resposta que mudou', async () => {
    const { corpos } = backend({ contas });
    await abrir();
    await userEvent.click(resposta(/entrado no saldo de Inter/, 'Sim'));
    await salvar();
    expect(corpos[url]).toEqual({
      valor: '300.00',
      data: hoje,
      descricao: 'Reserva',
      incluidoNoSaldoDoDestino: true,
    });
  });

  it('voltar para a data gravada traz de volta a resposta gravada', async () => {
    backend({ contas, linhas: [linha('-300.00', undefined, { incluidoNoSaldoInicial: true })] });
    await abrir();
    const mudarData = (data: string) =>
      fireEvent.change(screen.getByLabelText('Data'), { target: { value: data } });
    mudarData('2020-01-05');
    expect(screen.queryByRole('group', { name: /já tinha/ })).not.toBeInTheDocument();
    mudarData(hoje);
    expect(resposta(/saído do saldo de Nubank/, 'Sim')).toBeChecked();
  });

  it('trazer a data para o dia do saldo envia a resposta que está na tela', async () => {
    const antes = { data: `${mes}-01`, incluidoNoSaldoInicial: true };
    const referencia = '2020-01-10';
    const { corpos } = backend({
      contas: [{ ...nubank, dataReferencia: referencia }, inter],
      linhas: [linha('-300.00', undefined, antes)],
      daInter: [linhaDaInter('300.00', { data: antes.data })],
    });
    await abrir();
    fireEvent.change(screen.getByLabelText('Data'), { target: { value: referencia } });
    expect(resposta(/saído do saldo de Nubank/, 'Não')).toBeChecked();
    await salvar();
    expect(corpos[url]).toMatchObject({ data: referencia, incluidoNoSaldoDaOrigem: false });
  });

  it('falha ao buscar a linha da outra conta mostra erro, e não uma resposta inventada', async () => {
    backendContas({
      contas,
      extratos: { [urlExtrato('c-1', mes)]: [linha('-300.00')] },
      extras: { [urlExtrato('c-2', mes)]: () => erroJson(500, 'Erro') },
    });
    renderComApp(<App />, { rota: `/contas/c-1/transferencias/t-1/editar?mes=${mes}` });
    expect(await screen.findByRole('alert')).toBeInTheDocument();
    expect(screen.queryByLabelText('Valor')).not.toBeInTheDocument();
  });
});
