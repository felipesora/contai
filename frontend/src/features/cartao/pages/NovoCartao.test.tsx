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

  const ADICIONAR = { name: 'Adicionar compra parcelada' };
  const PERGUNTA =
    /^A 1ª parcela, da fatura de janeiro de 2027, já está no valor que você informou/;
  const compra = (numero: number) =>
    within(screen.getByRole('group', { name: `Compra parcelada ${numero}` }));
  const parcelada = async (numero: number, descricao: string, total: string, vezes: string) => {
    await userEvent.type(compra(numero).getByLabelText('Descrição (opcional)'), descricao);
    await userEvent.type(compra(numero).getByLabelText('Valor total da compra'), total);
    await userEvent.type(compra(numero).getByLabelText('Em quantas vezes'), vezes);
  };

  it('parcelada com a fatura zerada: não pergunta, e cria desde a atual', async () => {
    const { corpos } = backendCartoes({ escritas: criado });
    abrir();

    await preencher();
    await userEvent.click(await screen.findByRole('button', ADICIONAR));
    await userEvent.click(screen.getByRole('button', ADICIONAR));
    await userEvent.click(screen.getByRole('button', { name: 'Remover compra parcelada 2' }));
    await parcelada(1, 'Violão', '600', '3');
    expect(compra(1).queryByRole('radio')).not.toBeInTheDocument();
    expect(
      compra(1).getByText(/O app vai criar 3 parcelas, nas faturas de janeiro a março de 2027/),
    ).toBeInTheDocument();
    await salvar();

    await naLista();
    expect(corpos[CRIAR]).toEqual({
      ...BASE,
      parcelasEmAndamento: [
        {
          descricao: 'Violão',
          valorTotal: '-600.00',
          parcelas: 3,
          pagas: 0,
          faturaAtualIncluida: false,
          faturaAtual: '2027-01',
        },
      ],
    });
  });

  it('o valor da fatura mostra e esconde a pergunta, e cada compra tem a sua resposta', async () => {
    const { corpos } = backendCartoes({ escritas: criado });
    abrir();

    await preencher();
    await userEvent.click(await screen.findByRole('button', ADICIONAR));
    await parcelada(1, 'Violão', '600', '3');
    const quanto = screen.getByLabelText(QUANTO);
    await userEvent.clear(quanto);
    await userEvent.type(quanto, '350');
    expect(compra(1).getByRole('group', { name: PERGUNTA })).toBeInTheDocument();
    expect(compra(1).getByRole('radio', { name: 'Sim' })).toBeChecked();
    await userEvent.clear(quanto);
    expect(compra(1).queryByRole('group', { name: PERGUNTA })).not.toBeInTheDocument();
    await userEvent.type(quanto, '350');

    await userEvent.click(screen.getByRole('button', ADICIONAR));
    await parcelada(2, 'Tênis', '100', '3');
    await userEvent.click(compra(2).getByRole('radio', { name: 'Não' }));
    await salvar();

    await naLista();
    expect(corpos[CRIAR]).toMatchObject({
      parcelasEmAndamento: [
        { descricao: 'Violão', faturaAtualIncluida: true },
        { descricao: 'Tênis', faturaAtualIncluida: false },
      ],
    });
  });

  it('não falta nenhuma: não envia até acertar', async () => {
    const { corpos } = backendCartoes({ escritas: criado });
    abrir();

    await preencher();
    await userEvent.type(await screen.findByLabelText(QUANTO), '{Control>}a{/Control}350');
    await userEvent.click(screen.getByRole('button', ADICIONAR));
    await parcelada(1, 'Curso', '300', '3');
    await userEvent.click(compra(1).getByLabelText('Quantas você já pagou'));
    await userEvent.keyboard('2');
    expect(compra(1).getByText(/^Não falta nenhuma parcela/)).toBeInTheDocument();
    await salvar();

    expect(await compra(1).findByText(/Confira quantas você já pagou/)).toBeInTheDocument();
    expect(corpos).toEqual({});
  });

  it('sem as datas: não adiciona, e a que já estava na tela impede de salvar', async () => {
    let falhar = false;
    const { corpos } = backendCartoes({
      datas: () => (falhar ? erroJson(500, 'Erro interno') : Response.json([FATURA_ABERTA])),
      escritas: criado,
    });
    abrir();

    expect(await screen.findByText(/o app precisa das datas das faturas/)).toBeInTheDocument();
    expect(screen.queryByRole('button', ADICIONAR)).not.toBeInTheDocument();
    await preencher();
    await userEvent.click(await screen.findByRole('button', ADICIONAR));
    await parcelada(1, 'Violão', '600', '3');
    falhar = true;
    await userEvent.type(screen.getByLabelText('Dia em que vence'), '{Backspace}8');
    await screen.findByText(/Não foi possível buscar as datas das faturas/);
    await salvar();
    expect(await screen.findByText(/não dá para salvar as compras parceladas/)).toBeInTheDocument();
    expect(corpos).toEqual({});

    await userEvent.click(screen.getByRole('button', { name: 'Remover compra parcelada 1' }));
    await salvar();
    await naLista();
    expect(corpos[CRIAR]).toMatchObject({ parcelasEmAndamento: [] });
  });

  it('o último dia combina com o dia do mês: não mexe no outro nem avisa', async () => {
    backendCartoes({ escritas: criado });
    abrir();

    await preencher();
    const vence = within(screen.getByRole('group', { name: 'Quando vence' }));
    await userEvent.click(vence.getByRole('radio', { name: 'Último dia do mês' }));

    expect(screen.getByLabelText('Dia em que fecha')).not.toHaveValue('');
    expect(screen.queryByText(/mudou junto/)).not.toBeInTheDocument();
  });

  it('do dia útil para o último dia, avisa que o fechamento mudou junto', async () => {
    backendCartoes({ escritas: criado });
    abrir();

    await preencher();
    const fecha = within(screen.getByRole('group', { name: 'Quando fecha' }));
    const vence = within(screen.getByRole('group', { name: 'Quando vence' }));
    await userEvent.click(fecha.getByRole('radio', { name: /dia útil/ }));
    expect(screen.getByText(/O vencimento mudou junto/)).toBeInTheDocument();

    await userEvent.type(screen.getByLabelText('Dia útil em que fecha'), '5');
    await userEvent.click(vence.getByRole('radio', { name: 'Último dia do mês' }));
    expect(screen.getByText(/O fechamento mudou junto/)).toBeInTheDocument();

    await userEvent.type(screen.getByLabelText('Dia em que fecha'), '4');
    expect(screen.queryByText(/mudou junto/)).not.toBeInTheDocument();

    // Esta troca não mexe no fechamento: o aviso da anterior não pode voltar
    await userEvent.click(vence.getByRole('radio', { name: /Todo dia/ }));
    expect(screen.getByLabelText('Dia em que vence')).toHaveValue('');
    expect(screen.getByLabelText('Dia em que fecha')).toHaveValue('4');
    expect(screen.queryByText(/mudou junto/)).not.toBeInTheDocument();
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
