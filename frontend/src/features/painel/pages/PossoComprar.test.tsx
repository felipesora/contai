import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import type { Cartao } from '@/api/cartoes';
import type { Conta } from '@/api/contas';
import { ROTAS_CARTOES } from '@/api/rotas';
import type { RespostaDaCompra } from '@/features/painel/api/possoComprar';
import { backendPainel } from '@/features/painel/test/backendPainel';
import {
  aVista,
  comPoucoUso,
  opcaoFalsa,
  respostaFalsa,
} from '@/features/painel/test/possoComprarFalso';
import { ocultarValores } from '@/lib/valoresOcultos';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

const cartao = (id: string, nome: string): Cartao => {
  const fatura = {
    mesReferencia: '2027-01' as const,
    fechamento: '2027-01-10',
    vencimento: '2027-01-17',
    situacao: 'ABERTA' as const,
    total: '0.00',
    quitadaNaFatura: null,
  };
  return {
    id,
    nome,
    arquivado: false,
    fechamento: { tipo: 'DIA_FIXO', numero: 10 },
    vencimento: { tipo: 'DIA_FIXO', numero: 17 },
    conta: { id: 'c-1', nome: 'Inter', arquivada: false },
    limite: null,
    faturaAtual: fatura,
    aPagar: [],
    limiteDisponivel: null,
  };
};

type Opcoes = {
  resposta?: RespostaDaCompra | (() => Response | Promise<Response>);
  cartoes?: Cartao[] | (() => Response);
  contas?: Conta[];
};

/** `pedidos` guarda os parâmetros de cada consulta. */
async function abrir({
  resposta = respostaFalsa(),
  cartoes = [cartao('k-1', 'Nubank')],
  contas,
}: Opcoes = {}) {
  const { fetchMock } = backendPainel({
    contas,
    extras: {
      [ROTAS_CARTOES.cartoes]: () =>
        typeof cartoes === 'function' ? cartoes() : Response.json(cartoes),
    },
  });
  const padrao = fetchMock.getMockImplementation()!;
  const pedidos: Record<string, string>[] = [];
  fetchMock.mockImplementation(async (url, init) => {
    const [caminho, busca] = String(url).split('?');
    if (caminho !== '/api/painel/posso-comprar') return padrao(url, init);
    pedidos.push(Object.fromEntries(new URLSearchParams(busca)));
    return typeof resposta === 'function' ? resposta() : Response.json(resposta);
  });
  renderComApp(<App />, { rota: '/posso-comprar' });
  await screen.findByRole('heading', { name: 'Posso comprar?' });
  return { pedidos };
}

const campoValor = () => screen.findByLabelText('Valor da compra');
const botao = () => screen.getByRole('button', { name: 'Avaliar' });
async function avaliar(valor = '2.000,00') {
  await userEvent.type(await campoValor(), valor);
  await userEvent.click(botao());
}
const titulo = (name: string | RegExp) => screen.findByRole('heading', { level: 2, name });
const TITULO_3X = /^Melhor em 3x de R\$\s666,68$/;
const formas = () => within(screen.getByRole('list', { name: 'Formas de pagar' }));
const forma = (nome: RegExp) => formas().getByRole('button', { name: nome });
/** Só as da tela: o aviso que some sozinho tem a dele, fora do `main`. */
const regioes = () => within(screen.getByRole('main')).getAllByRole('status');
const conta = () => within(screen.getByRole('region', { name: 'Se você comprar hoje' }));
/** Como a pessoa vê: sem o "mais" e o "menos" que só o leitor de tela lê. */
const linhas = () =>
  conta()
    .getAllByRole('term')
    .map((rotulo) => {
      const linha = rotulo.parentElement!.cloneNode(true) as HTMLElement;
      linha.querySelectorAll('.sr-only').forEach((escondido) => escondido.remove());
      return linha.textContent!.replace(/\u00a0/g, ' ');
    });

beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'], now: new Date('2027-01-05T15:00:00Z') });
});
afterEach(() => {
  vi.useRealTimers();
  vi.restoreAllMocks();
  act(() => ocultarValores(false));
});

describe('formulário', () => {
  it('nada é pedido nem mostrado antes de avaliar; Enter também avalia', async () => {
    const { pedidos } = await abrir();
    await userEvent.type(await campoValor(), '2.000,00');
    expect(pedidos).toEqual([]);
    expect(screen.queryByRole('heading', { level: 2 })).not.toBeInTheDocument();

    await userEvent.keyboard('{Enter}');
    expect(await titulo(TITULO_3X)).toBeInTheDocument();
    expect(pedidos).toEqual([{ valor: '2000.00', parcelasMaximas: '12', cartaoId: 'k-1' }]);
  });

  it('sem valor, o erro fica no campo e nada é pedido', async () => {
    const { pedidos } = await abrir();
    await campoValor();
    await userEvent.click(botao());
    expect(await campoValor()).toHaveAccessibleDescription(
      'Digite o valor da compra, por exemplo 2.000,00.',
    );
    expect(pedidos).toEqual([]);
  });

  it('o erro no preço à vista abre a área fechada', async () => {
    const { pedidos } = await abrir();
    await campoValor();
    const area = screen.getByRole('group');
    await userEvent.type(screen.getByLabelText('Preço à vista, com desconto'), '3000');
    expect(area).not.toHaveAttribute('open');
    await avaliar();
    expect(
      await screen.findByText('O preço à vista não pode ser maior que o valor da compra.'),
    ).toBeVisible();
    expect(area).toHaveAttribute('open');
    expect(pedidos).toEqual([]);
  });

  it('desconto e parcelas vão na consulta', async () => {
    const { pedidos } = await abrir();
    await campoValor();
    await userEvent.click(screen.getByText('Tem desconto à vista ou limite de parcelas?'));
    await userEvent.type(screen.getByLabelText('Preço à vista, com desconto'), '1.900');
    await userEvent.selectOptions(screen.getByLabelText('Parcelas sem juros, até'), '6x');
    await avaliar();
    await titulo(TITULO_3X);
    expect(pedidos).toEqual([
      { valor: '2000.00', valorAVista: '1900.00', parcelasMaximas: '6', cartaoId: 'k-1' },
    ]);
  });

  it('sem cartão, convida a cadastrar e consulta sem cartão', async () => {
    const { pedidos } = await abrir({
      cartoes: [],
      resposta: respostaFalsa({ recomendada: 0, opcoes: [aVista({ impedimento: null })] }),
    });
    expect(await screen.findByRole('link', { name: 'Cadastrar cartão' })).toHaveAttribute(
      'href',
      '/cartoes/novo',
    );
    expect(screen.queryByLabelText('Cartão')).not.toBeInTheDocument();
    await avaliar();
    await titulo('Pode comprar à vista');
    expect(pedidos).toEqual([{ valor: '2000.00', parcelasMaximas: '12' }]);
  });

  it('com um cartão, não há campo; com dois, o primeiro vem escolhido e dá para trocar', async () => {
    const { pedidos } = await abrir({ cartoes: [cartao('k-1', 'Inter'), cartao('k-2', 'Nubank')] });
    const campo = await screen.findByLabelText('Cartão');
    expect(campo).toHaveValue('k-1');
    await userEvent.selectOptions(campo, 'Nubank');
    await avaliar();
    await titulo(TITULO_3X);
    expect(pedidos[0].cartaoId).toBe('k-2');
  });

  it('um cartão só: sem o campo', async () => {
    await abrir();
    await campoValor();
    expect(screen.queryByLabelText('Cartão')).not.toBeInTheDocument();
    expect(screen.queryByText(/Cadastre um cartão/)).not.toBeInTheDocument();
  });
});

describe('resposta', () => {
  it('só a resposta principal fica na região anunciada', async () => {
    await abrir({ resposta: respostaFalsa({ avisos: ['RECEITA_ATRASADA'] }) });
    await avaliar();
    await titulo(TITULO_3X);
    const [regiao, ...outras] = regioes();
    expect(outras).toEqual([]);
    expect(within(regiao).getAllByRole('heading')).toHaveLength(1);
    expect(within(regiao).queryByRole('button')).not.toBeInTheDocument();
    expect(screen.getByRole('note')).toHaveTextContent(/receita atrasada/);
    expect(screen.getByRole('link', { name: 'Ver recorrências' })).toHaveAttribute(
      'href',
      '/recorrencias',
    );
    expect(screen.getByText(/não uma consultoria financeira/)).toBeInTheDocument();
  });

  it('mudar um campo marca como desatualizada; voltar ou avaliar de novo limpa', async () => {
    const { pedidos } = await abrir();
    await avaliar('2000');
    await titulo(TITULO_3X);
    const aviso = () => screen.queryByText(/está desatualizada/);
    expect(aviso()).not.toBeInTheDocument();

    await userEvent.type(await campoValor(), '0');
    expect(aviso()).toBeInTheDocument();
    await userEvent.type(await campoValor(), '{Backspace}');
    expect(aviso()).not.toBeInTheDocument();

    await userEvent.type(await campoValor(), '0');
    expect(pedidos).toHaveLength(1);
    await userEvent.click(botao());
    await titulo(TITULO_3X);
    expect(aviso()).not.toBeInTheDocument();
    expect(pedidos.map(({ valor }) => valor)).toEqual(['2000.00', '20000.00']);
  });

  it('avaliar de novo com os mesmos valores busca outra vez', async () => {
    const { pedidos } = await abrir();
    await avaliar();
    await titulo(TITULO_3X);
    await userEvent.click(botao());
    await waitFor(() => expect(pedidos).toHaveLength(2));
    expect(await titulo(TITULO_3X)).toBeInTheDocument();
  });

  it('sem renda: só o card e o botão', async () => {
    await abrir({
      resposta: respostaFalsa({ situacao: 'SEM_RENDA', recomendada: null, opcoes: [] }),
    });
    await avaliar();
    await titulo('Ainda não consigo avaliar');
    expect(screen.getByRole('link', { name: 'Cadastrar salário' })).toHaveAttribute(
      'href',
      '/recorrencias/nova',
    );
    expect(screen.getAllByRole('heading', { level: 2 })).toHaveLength(1);
  });

  it('conta negativa também mostra as opções, a partir de "À vista"', async () => {
    await abrir({
      resposta: respostaFalsa({
        situacao: 'CONTA_NEGATIVA',
        recomendada: null,
        contaNegativaEm: '2027-01-06',
      }),
    });
    await avaliar();
    await titulo('Agora não');
    expect(forma(/^À vista/)).toHaveAttribute('aria-pressed', 'true');
    expect(conta().getByText('Pagando à vista')).toBeInTheDocument();
    expect(await titulo('O que eu considerei')).toBeInTheDocument();
  });

  it('o que foi considerado', async () => {
    await abrir();
    await avaliar();
    await titulo(TITULO_3X);
    const bloco = screen.getByRole('region', { name: 'O que eu considerei' });
    const pares = [...bloco.querySelectorAll('dl > div')].map((div) =>
      div.textContent!.replace(/\u00a0/g, ' '),
    );
    expect(pares).toEqual([
      'Saldo hoje, sem investimentosR$ 1.800,00',
      'Renda por mêsR$ 4.000,00',
      'Contas fixas por mêsR$ 1.500,00',
      'Parcelas que você já tem em fevereiroR$ 300,00',
      'Limite livre no cartãoR$ 7.100,00',
      'Gastos do dia a dia por mêsmédia dos últimos 90 diasR$ 1.350,00',
    ]);
  });

  it('as parcelas aparecem com zero, e somem quando não vêm', async () => {
    const com = (
      parcelasExistentes: RespostaDaCompra['considerado']['parcelasExistentes'],
    ): RespostaDaCompra => {
      const resposta = respostaFalsa();
      return { ...resposta, considerado: { ...resposta.considerado, parcelasExistentes } };
    };
    let resposta = com({ mes: '2027-01', valor: '0.00' });
    await abrir({ resposta: () => Response.json(resposta) });
    await avaliar();
    const rotulo = await screen.findByText('Parcelas que você já tem em janeiro');
    expect(rotulo.parentElement).toHaveTextContent(/R\$\s0,00$/);

    resposta = com(null);
    await userEvent.click(botao());
    await waitFor(() =>
      expect(screen.queryByText(/Parcelas que você já tem/)).not.toBeInTheDocument(),
    );
    expect(await titulo('O que eu considerei')).toBeInTheDocument();
  });

  it.each(['SO_MOSTRA', 'ESPERAR', 'CONTA_NEGATIVA'] as const)(
    'com pouco uso, em %s, não diz que descontou os gastos do dia a dia',
    async (situacao) => {
      await abrir({
        resposta: comPoucoUso({
          situacao,
          recomendada: situacao === 'SO_MOSTRA' ? 3 : null,
          contaNegativaEm: '2027-01-06',
        }),
      });
      await avaliar();
      await titulo('Se você comprar hoje');
      expect(conta().queryByText(/gastos do dia a dia/)).not.toBeInTheDocument();
      expect(screen.getByText('Ainda não sei')).toBeInTheDocument();
    },
  );
});

describe('formas de pagar e conta', () => {
  it('começa na recomendada, sem as linhas zeradas', async () => {
    await abrir();
    await avaliar();
    await titulo(TITULO_3X);
    expect(forma(/^3x/)).toHaveAttribute('aria-pressed', 'true');
    expect(forma(/^3x/)).toHaveTextContent(/Melhor opção/);
    expect(linhas()).toEqual([
      'Você tem hojeR$ 1.800,00',
      'Seus gastos do dia a dia− R$ 49,32',
      'Esta compra (a 1ª parcela sai em 11 de fevereiro)R$ 0,00',
      'Sobra até 6 de janeiro, véspera de receberR$ 1.750,68',
      'Vai receber+ R$ 8.000,00',
      'Contas a pagar− R$ 3.000,00',
      'Faturas que já existem− R$ 600,00',
      'Seus gastos do dia a dia− R$ 2.909,58',
      'Esta compra (1ª de 3 parcelas)− R$ 666,68',
      'Sobra até 6 de março, véspera de receberR$ 2.574,42',
      'Depois disso, ainda falta pagar 2 parcelasR$ 1.333,32',
    ]);
    expect(conta().getByText(/^Pagando em 3x de R\$\s666,68$/)).toBeInTheDocument();
    expect(conta().getByText(/^Sobram R\$\s1\.750,68$/)).toBeInTheDocument();
    expect(conta().getByText('No período mais apertado')).toBeInTheDocument();
  });

  it('sem conhecer os gastos, as outras linhas e quanto dá por dia', async () => {
    await abrir({ resposta: comPoucoUso() });
    await avaliar();
    await titulo('Se você comprar hoje');
    expect(linhas()).toEqual([
      'Você tem hojeR$ 1.800,00',
      'Esta compra (a 1ª parcela sai em 11 de fevereiro)R$ 0,00',
      'Sobra até 6 de janeiro, véspera de receberR$ 1.800,00',
      'Vai receber+ R$ 8.000,00',
      'Contas a pagar− R$ 3.000,00',
      'Faturas que já existem− R$ 600,00',
      'Esta compra (1ª de 3 parcelas)− R$ 666,68',
      'Sobra até 6 de março, véspera de receberR$ 5.533,32',
      'Depois disso, ainda falta pagar 2 parcelasR$ 1.333,32',
    ]);
    // O leitor de tela ouve o sinal por extenso
    expect(conta().getByText('Vai receber').parentElement).toHaveTextContent(/mais R\$/);
    expect(conta().getByText('Contas a pagar').parentElement).toHaveTextContent(/menos R\$/);
    expect(conta().getByText(/^Dá R\$\s73 por dia, por 32 dias$/)).toBeInTheDocument();
  });

  it('o peso na renda fica em outra linha, e à vista não tem', async () => {
    await abrir();
    await avaliar();
    await titulo(TITULO_3X);
    const peso = 'Somando todas as parcelas, 24% da renda';
    expect(within(forma(/^3x/)).getByText(peso)).toBeInTheDocument();
    expect(within(forma(/^3x/)).getByText(/^R\$\s666,68 por mês$/)).toBeInTheDocument();
    expect(within(forma(/^1x/)).getByText(/^R\$\s2\.000,00$/)).toBeInTheDocument();
    expect(forma(/^À vista/)).not.toHaveTextContent(/da renda/);
  });

  it('escolher outra muda a conta, sem consulta nova, e mantém o foco e o anúncio', async () => {
    const { pedidos } = await abrir();
    await avaliar();
    await titulo(TITULO_3X);
    const anunciado = regioes()[0].innerHTML;

    await userEvent.click(forma(/^À vista/));
    expect(forma(/^À vista/)).toHaveFocus();
    expect(forma(/^À vista/)).toHaveAttribute('aria-pressed', 'true');
    expect(forma(/^3x/)).toHaveAttribute('aria-pressed', 'false');
    expect(linhas()).toEqual([
      'Você tem hojeR$ 1.800,00',
      'Seus gastos do dia a dia− R$ 49,32',
      'Esta compra− R$ 2.000,00',
      'Falta em 6 de janeiro-R$ 249,32',
      'Vai receber+ R$ 8.000,00',
      'Contas a pagar− R$ 3.000,00',
      'Faturas que já existem− R$ 600,00',
      'Seus gastos do dia a dia− R$ 2.909,58',
      'Sobra até 6 de março, véspera de receberR$ 1.241,10',
    ]);
    expect(conta().getByText(/^-R\$\s249,32$/)).toHaveClass('text-erro');
    expect(conta().getByText(/^Faltam R\$\s249,32$/)).toBeInTheDocument();
    expect(regioes()[0].innerHTML).toBe(anunciado);
    expect(pedidos).toHaveLength(1);
  });

  it('uma avaliação nova volta à recomendada', async () => {
    await abrir();
    await avaliar();
    await titulo(TITULO_3X);
    await userEvent.click(forma(/^2x/));
    await userEvent.click(botao());
    await waitFor(() => expect(forma(/^3x/)).toHaveAttribute('aria-pressed', 'true'));
  });
});

describe('valores ocultos', () => {
  it('sem valor, sem percentual da renda e sem a cor do negativo', async () => {
    act(() => ocultarValores(true));
    await abrir({
      resposta: respostaFalsa({
        avisos: ['GASTO_BAIXO'],
        opcoes: [aVista(), opcaoFalsa()],
      }),
    });
    await avaliar();
    await titulo('Melhor em 3x de R$ ••••');
    await userEvent.click(forma(/^À vista/));
    const tela = screen.getByRole('main');
    expect(tela).not.toHaveTextContent(/R\$\s*\d|\d,\d{2}|\d% da renda/);
    expect(tela.querySelectorAll('dl .text-erro')).toHaveLength(0);
    expect(conta().getByText('Faltam R$ ••••')).toBeInTheDocument();
    // O que a pessoa digitou continua no campo
    expect(await campoValor()).toHaveValue('2.000,00');
  });
});

describe('estados', () => {
  it('carregando: o botão avisa, e a região diz o que está acontecendo', async () => {
    let responder!: (resposta: Response) => void;
    await abrir({ resposta: () => new Promise((resolve) => (responder = resolve)) });
    await avaliar();
    expect(await screen.findByRole('button', { name: 'Avaliando…' })).toBeDisabled();
    expect(regioes()[0]).toHaveTextContent('Avaliando a compra…');
    await act(async () => responder(Response.json(respostaFalsa())));
    expect(await titulo(TITULO_3X)).toBeInTheDocument();
    expect(botao()).toBeEnabled();
  });

  it('erro com "tentar de novo", sem apagar o que foi digitado', async () => {
    let falhar = true;
    await abrir({
      resposta: () => (falhar ? erroJson(500, 'Falhou') : Response.json(respostaFalsa())),
    });
    await avaliar();
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível avaliar a compra: Falhou',
    );
    expect(await campoValor()).toHaveValue('2.000,00');
    falhar = false;
    await userEvent.click(screen.getByRole('button', { name: 'Tentar de novo' }));
    expect(await titulo(TITULO_3X)).toBeInTheDocument();
  });

  it('se os cartões falharem, não convida a cadastrar um', async () => {
    let falhar = true;
    await abrir({ cartoes: () => (falhar ? erroJson(500, 'Falhou') : Response.json([])) });
    expect(await screen.findByRole('alert')).toHaveTextContent(/carregar seus cartões/);
    expect(screen.queryByText(/Cadastre um cartão/)).not.toBeInTheDocument();
    falhar = false;
    await userEvent.click(screen.getByRole('button', { name: 'Tentar de novo' }));
    expect(await campoValor()).toBeInTheDocument();
  });

  it('sem nenhuma conta, o convite no lugar do formulário', async () => {
    await abrir({ contas: [] });
    expect(await screen.findByRole('link', { name: 'Criar a primeira conta' })).toBeInTheDocument();
    expect(screen.queryByLabelText('Valor da compra')).not.toBeInTheDocument();
  });
});
