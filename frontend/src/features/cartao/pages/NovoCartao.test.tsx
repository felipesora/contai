import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CONTAS } from '@/api/rotas';
import {
  backendCartoes,
  cartaoFalso,
  contaFalsa,
  FATURA_ABERTA,
  FATURA_FECHADA,
} from '@/features/cartao/test/backendCartoes';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const CRIAR = 'POST /api/cartoes';
const criado = { [CRIAR]: () => Response.json(cartaoFalso(), { status: 201 }) };
const QUANTO = 'Quanto já tem nessa fatura?';

function abrir() {
  renderComApp(<App />, { rota: '/cartoes/novo' });
}

async function preencher() {
  await userEvent.type(await screen.findByLabelText('Nome do cartão'), 'Nubank');
  await userEvent.type(screen.getByLabelText('Dia em que fecha'), '10');
  await userEvent.type(screen.getByLabelText('Dia em que vence'), '17');
}

const salvar = async () =>
  userEvent.click(await screen.findByRole('button', { name: 'Cadastrar cartão' }));

const naLista = () => screen.findByRole('heading', { name: 'Cartões' });

const BASE = {
  nome: 'Nubank',
  fechamento: { tipo: 'DIA_FIXO', numero: 10 },
  vencimento: { tipo: 'DIA_FIXO', numero: 17 },
  contaId: 'c-1',
  limite: null,
  valoresIniciais: [],
  parcelasEmAndamento: [],
};

// O campo guarda o nome em `value`: como texto na tela, ele só está no desenho
const noDesenho = (texto: string) => screen.getByText(texto).closest('[style]');

describe('NovoCartao', () => {
  it('o desenho acompanha o nome e as datas, sem o leitor de tela ler', async () => {
    backendCartoes();
    abrir();

    const nome = await screen.findByLabelText('Nome do cartão');
    expect(screen.getByText('Nome do cartão', { selector: 'p' }).closest('[style]')).toHaveStyle({
      backgroundColor: '#0f4c5c',
    });

    await userEvent.type(nome, 'Nubank');
    expect(noDesenho('Nubank')).toHaveStyle({ backgroundColor: '#820ad1' });
    expect(screen.getByText('Nubank').closest('[aria-hidden="true"]')).toBeInTheDocument();
    await userEvent.clear(nome);
    await userEvent.type(nome, 'Itaú');
    expect(noDesenho('Itaú')).toHaveStyle({ backgroundColor: '#ec7000' });

    await userEvent.type(screen.getByLabelText('Dia em que fecha'), '3');
    expect(noDesenho('dia 3')).toBeInTheDocument();
    const fecha = screen.getByRole('group', { name: 'Quando fecha' });
    await userEvent.click(within(fecha).getByRole('radio', { name: 'Último dia do mês' }));
    expect(noDesenho('último dia')).toBeInTheDocument();
  });

  it('cria com uma fatura: mostra as datas e envia o valor negativo e o limite', async () => {
    const { corpos } = backendCartoes({ escritas: criado });
    abrir();

    await preencher();
    // As datas vêm do backend; o modo escolhido vai escrito do lado, para um modo errado aparecer
    expect(
      await screen.findByText(
        'Na fatura de janeiro de 2027: fecha em 11/01/2027 (dia 10) e vence em 18/01/2027 (dia 17).',
      ),
    ).toBeInTheDocument();
    expect(screen.getByText(/Se cair em dia sem banco/)).toBeInTheDocument();
    expect(screen.queryByText(/Sábado não conta/)).not.toBeInTheDocument();
    const quanto = screen.getByLabelText(QUANTO);
    expect(quanto).toHaveValue('0,00');
    // Focar seleciona o zero, e a pessoa digita por cima
    await userEvent.click(quanto);
    await userEvent.keyboard('350,90');
    await userEvent.type(screen.getByLabelText('Limite (opcional)'), '5.000,00');
    await salvar();

    await naLista();
    expect(screen.getAllByText('Cartão Nubank cadastrado.')).toHaveLength(1);
    expect(corpos[CRIAR]).toEqual({
      ...BASE,
      limite: '5000.00',
      valoresIniciais: [{ mesReferencia: '2027-01', valor: '-350.90' }],
    });
  });

  it('com duas faturas, separa a fechada da aberta e não envia a que ficou em zero', async () => {
    const { corpos } = backendCartoes({
      datas: () => Response.json([FATURA_FECHADA, FATURA_ABERTA]),
      escritas: criado,
    });
    abrir();

    await preencher();
    const fechada = within(await screen.findByRole('group', { name: 'Fatura fechada' }));
    const aberta = within(screen.getByRole('group', { name: 'Fatura atual, ainda aberta' }));
    expect(fechada.getByText('Fechou em 10/12/2026 e vence em 21/12/2026.')).toBeInTheDocument();
    expect(aberta.getByLabelText(QUANTO)).toHaveValue('0,00');
    await userEvent.clear(fechada.getByLabelText(QUANTO));
    await userEvent.type(fechada.getByLabelText(QUANTO), '800');
    await salvar();

    await naLista();
    expect(corpos[CRIAR]).toEqual({
      ...BASE,
      valoresIniciais: [{ mesReferencia: '2026-12', valor: '-800.00' }],
    });
  });

  it('envia as parcelas em andamento e deixa de fora a que foi removida', async () => {
    const { corpos } = backendCartoes({ escritas: criado });
    abrir();

    await preencher();
    const adicionar = screen.getByRole('button', { name: 'Adicionar compra parcelada' });
    await userEvent.click(adicionar);
    await userEvent.click(adicionar);
    await userEvent.click(screen.getByRole('button', { name: 'Remover compra parcelada 2' }));
    const compra = within(screen.getByRole('group', { name: 'Compra parcelada 1' }));
    expect(compra.getByText(/Não conte a parcela da fatura atual/)).toBeInTheDocument();
    await userEvent.type(compra.getByLabelText('Descrição (opcional)'), 'Geladeira');
    await userEvent.type(compra.getByLabelText('Valor da parcela'), '250');
    await userEvent.type(compra.getByLabelText('Quantas parcelas faltam'), '5');
    await salvar();

    await naLista();
    expect(corpos[CRIAR]).toEqual({
      ...BASE,
      parcelasEmAndamento: [{ descricao: 'Geladeira', valorDaParcela: '-250.00', faltam: 5 }],
    });
  });

  it('trocar para dia útil muda os dois campos e limpa os números', async () => {
    const { corpos } = backendCartoes({ escritas: criado });
    abrir();

    await preencher();
    const fecha = within(screen.getByRole('group', { name: 'Quando fecha' }));
    const vence = within(screen.getByRole('group', { name: 'Quando vence' }));
    await userEvent.click(vence.getByRole('radio', { name: /dia útil/ }));

    expect(fecha.getByRole('radio', { name: /dia útil/ })).toBeChecked();
    expect(screen.getByLabelText('Dia útil em que fecha')).toHaveValue('');
    expect(screen.getByLabelText('Dia útil em que vence')).toHaveValue('');
    // Sem frase de ajuda em cada campo: a prévia da fatura já explica
    expect(screen.queryByRole('note')).not.toBeInTheDocument();

    await userEvent.type(screen.getByLabelText('Dia útil em que fecha'), '3');
    await userEvent.type(screen.getByLabelText('Dia útil em que vence'), '8');
    // Uma vez só, e no lugar da frase do dia sem banco, que não acontece com dia útil
    expect(await screen.findAllByText('Sábado não conta como dia útil.')).toHaveLength(1);
    expect(screen.queryByText(/Se cair em dia sem banco/)).not.toBeInTheDocument();
    await salvar();

    await naLista();
    expect(corpos[CRIAR]).toMatchObject({
      fechamento: { tipo: 'DIA_UTIL', numero: 3 },
      vencimento: { tipo: 'DIA_UTIL', numero: 8 },
    });
  });

  it('regra incompleta não busca as datas', async () => {
    const { buscasDeDatas } = backendCartoes();
    abrir();

    await userEvent.type(await screen.findByLabelText('Dia em que fecha'), '10');
    expect(buscasDeDatas()).toEqual([]);

    await userEvent.type(screen.getByLabelText('Dia em que vence'), '9');
    await waitFor(() =>
      expect(buscasDeDatas()).toEqual([
        '/api/cartoes/datas?fechamentoTipo=DIA_FIXO&fechamentoNumero=10&vencimentoTipo=DIA_FIXO&vencimentoNumero=9',
      ]),
    );
  });

  it('erro ao buscar as datas avisa e não impede de salvar', async () => {
    const { corpos } = backendCartoes({
      datas: () => erroJson(500, 'Erro interno'),
      escritas: criado,
    });
    abrir();

    await preencher();
    expect(
      await screen.findByText(/Não foi possível buscar as datas das faturas/),
    ).toBeInTheDocument();
    await salvar();

    await naLista();
    expect(corpos[CRIAR]).toEqual(BASE);
  });

  it('espera as datas antes de deixar salvar', async () => {
    backendCartoes({ datas: () => new Promise<Response>(() => {}) });
    abrir();

    await preencher();

    expect(await screen.findByRole('button', { name: 'Buscando as datas…' })).toBeDisabled();
  });

  it('mostra os erros embaixo dos campos e não envia', async () => {
    const { corpos } = backendCartoes({ escritas: criado });
    abrir();

    await screen.findByLabelText('Nome do cartão');
    await salvar();

    expect(await screen.findByText('Informe o nome do cartão.')).toBeInTheDocument();
    expect(screen.getAllByText('Informe um dia de 1 a 31.')).toHaveLength(2);
    expect(corpos).toEqual({});
  });

  it('mostra o erro da API sem perder o que foi digitado', async () => {
    backendCartoes({ escritas: { [CRIAR]: () => erroJson(422, 'Recusado pela API.') } });
    abrir();

    await preencher();
    await salvar();

    expect(await screen.findByText('Recusado pela API.')).toBeInTheDocument();
    expect(screen.getByLabelText('Nome do cartão')).toHaveValue('Nubank');
  });

  it('com mais de uma conta, pede a escolha e não oferece a de investimento', async () => {
    backendCartoes({
      contas: [
        contaFalsa(),
        contaFalsa({ id: 'c-2', nome: 'Itaú' }),
        contaFalsa({ id: 'c-3', nome: 'CDB', tipo: 'INVESTIMENTO' }),
      ],
    });
    abrir();

    const conta = await screen.findByLabelText('Conta que paga a fatura');
    expect(conta).toHaveValue('');
    expect(within(conta).getByRole('option', { name: 'Itaú' })).toBeInTheDocument();
    expect(within(conta).queryByRole('option', { name: 'CDB' })).not.toBeInTheDocument();
  });

  it('sem conta que pague a fatura, convida a criar uma', async () => {
    backendCartoes({ contas: [contaFalsa({ tipo: 'INVESTIMENTO' })] });
    abrir();

    expect(await screen.findByText(/Conta de investimento não serve/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Criar outra conta' })).toHaveAttribute(
      'href',
      '/contas/nova',
    );
  });

  it('erro nas contas mostra "Tentar de novo"', async () => {
    backendCartoes({ extras: { [ROTAS_CONTAS.contas]: () => erroJson(500, 'Fora do ar') } });
    abrir();

    expect(await screen.findByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });
});
