import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import type { Cartao } from '@/api/cartoes';
import { ROTAS_CARTOES, ROTAS_RECORRENCIAS } from '@/api/rotas';
import type { Previstos } from '@/features/recorrencia/api/previstos';
import {
  backendRecorrencias,
  chamadas,
  contaFalsa,
  porMetodo,
  previstoFalso,
  recorrenciaFalsa,
} from '@/features/recorrencia/test/backendRecorrencias';
import { hojeIso } from '@/lib/datas';
import { mesAtual, somarMeses } from '@/lib/mes';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const mes = mesAtual();
const mesPassado = somarMeses(mes, -1);
const nubank = contaFalsa({ id: 'c-1', nome: 'Nubank' });
const itau = contaFalsa({ id: 'c-2', nome: 'Itaú' });

const fatura = {
  mesReferencia: mes,
  fechamento: `${mes}-05`,
  vencimento: `${mes}-11`,
  situacao: 'ABERTA' as const,
  total: '0.00',
  quitadaNaFatura: null,
};
const cartao = (id: string, nome: string): Cartao => ({
  id,
  nome,
  arquivado: false,
  fechamento: { tipo: 'DIA_FIXO', numero: 5 },
  vencimento: { tipo: 'DIA_FIXO', numero: 11 },
  conta: { id: 'c-1', nome: 'Nubank', arquivada: false },
  limite: null,
  faturaAtual: fatura,
  aPagar: [],
  limiteDisponivel: null,
});
const roxo = cartao('k-1', 'Roxo');
const inter = cartao('k-2', 'Cartão Inter');

const netflix = recorrenciaFalsa({
  id: 'r-n',
  nome: 'Netflix',
  valor: '-55.90',
  regra: { tipo: 'DIA_FIXO', numero: 15 },
  conta: null,
  cartao: { id: 'k-1', nome: 'Roxo', arquivado: false },
});

function backend({
  cartoes = [roxo, inter] as Cartao[],
  ativas = [netflix],
  previstos = {} as Record<string, Previstos>,
  extras = {},
} = {}) {
  return backendRecorrencias({
    contas: [nubank, itau],
    ativas,
    previstos,
    extras: {
      [ROTAS_CARTOES.cartoes]: () => Response.json(cartoes),
      [ROTAS_RECORRENCIAS.recorrencias]: porMetodo({
        GET: () => Response.json(ativas),
        POST: () => Response.json(netflix, { status: 201 }),
      }),
      [ROTAS_RECORRENCIAS.recorrencia('r-n')]: porMetodo({ PUT: () => Response.json(netflix) }),
      ...extras,
    },
  });
}

const salvar = (nome: string) => userEvent.click(screen.getByRole('button', { name: nome }));
const naLista = () => screen.findByRole('heading', { name: 'Recorrências' });

async function preencher() {
  await userEvent.type(await screen.findByLabelText('Nome'), 'Netflix');
  await userEvent.type(screen.getByLabelText('Valor'), '55,90');
  await userEvent.type(screen.getByLabelText('Dia do mês'), '15');
}

describe('cadastro no cartão', () => {
  it('cria no cartão: sem conta no corpo, frase do cartão e primeira data sem dia de banco', async () => {
    const { corpos, fetchMock } = backend();
    renderComApp(<App />, { rota: '/recorrencias/nova' });

    await preencher();
    await userEvent.click(screen.getByRole('radio', { name: 'Um cartão' }));
    expect(screen.queryByLabelText('Conta')).not.toBeInTheDocument();
    expect(screen.getByText('Cai nesse dia, mesmo no fim de semana.')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('radio', { name: /dia útil/ }));
    expect(screen.getByText('Sábado não conta como dia útil.')).toBeInTheDocument();
    // O número digitado continua: volta a ser o dia 15
    await userEvent.click(screen.getByRole('radio', { name: 'Todo dia …' }));
    expect(screen.getByLabelText('Cartão')).toHaveValue('');
    await screen.findByRole('option', { name: 'Roxo' });
    await userEvent.selectOptions(screen.getByLabelText('Cartão'), 'k-1');
    await waitFor(() =>
      expect(chamadas(fetchMock).some((c) => c.includes('noCartao=true'))).toBe(true),
    );
    await salvar('Criar recorrência');

    await naLista();
    expect(corpos[ROTAS_RECORRENCIAS.recorrencias]).toEqual({
      nome: 'Netflix',
      tipo: 'DESPESA',
      valor: '-55.90',
      cartaoId: 'k-1',
      categoriaId: null,
      frequencia: 'MENSAL',
      mesDoAno: null,
      regra: { tipo: 'DIA_FIXO', numero: 15 },
      inicio: mes,
    });
  });

  it('na conta, o corpo continua sem cartão', async () => {
    const { corpos } = backend();
    renderComApp(<App />, { rota: '/recorrencias/nova' });

    await preencher();
    await userEvent.selectOptions(screen.getByLabelText('Conta'), 'c-2');
    await salvar('Criar recorrência');

    await naLista();
    expect(corpos[ROTAS_RECORRENCIAS.recorrencias]).toMatchObject({ contaId: 'c-2' });
    expect(corpos[ROTAS_RECORRENCIAS.recorrencias]).not.toHaveProperty('cartaoId');
  });

  it('receita não escolhe cartão, e trocar para receita volta para conta', async () => {
    const { fetchMock } = backend({ cartoes: [roxo] });
    renderComApp(<App />, { rota: '/recorrencias/nova' });

    await screen.findByLabelText('Nome');
    // Espera a lista de cartões, que o formulário busca ao abrir
    await waitFor(() => expect(chamadas(fetchMock)).toContain(`GET ${ROTAS_CARTOES.cartoes}`));
    await waitFor(() => new Promise((r) => setTimeout(r, 0)));
    await userEvent.click(screen.getByRole('radio', { name: 'Um cartão' }));
    // Com um cartão só, ele já vem escolhido
    expect(screen.getByLabelText('Cartão')).toHaveValue('k-1');
    await userEvent.click(screen.getByRole('radio', { name: 'Receita' }));

    expect(screen.queryByRole('radio', { name: 'Um cartão' })).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Cartão')).not.toBeInTheDocument();
    expect(screen.getByLabelText('Conta')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('radio', { name: 'Despesa' }));
    expect(screen.getByRole('radio', { name: 'Uma conta' })).toBeChecked();
  });

  it('sem cartões, convida a criar o primeiro', async () => {
    const { corpos } = backend({ cartoes: [] });
    renderComApp(<App />, { rota: '/recorrencias/nova' });

    await preencher();
    await userEvent.click(screen.getByRole('radio', { name: 'Um cartão' }));
    expect(
      await screen.findByRole('link', { name: 'Cadastrar o primeiro cartão' }),
    ).toHaveAttribute('href', '/cartoes/novo');
    await salvar('Criar recorrência');
    expect(screen.getByText('Você ainda não tem cartões.')).toHaveClass('text-erro');
    expect(corpos).toEqual({});
  });

  it('edita trocando o cartão pela conta e mantém o cartão quando não troca', async () => {
    const { corpos } = backend();
    renderComApp(<App />, { rota: '/recorrencias/r-n/editar' });

    expect(await screen.findByRole('radio', { name: 'Um cartão' })).toBeChecked();
    expect(screen.getByLabelText('Cartão')).toHaveValue('k-1');
    await salvar('Salvar recorrência');
    await naLista();
    expect(corpos[ROTAS_RECORRENCIAS.recorrencia('r-n')]).toEqual({
      nome: 'Netflix',
      valor: '-55.90',
      categoriaId: null,
      regra: { tipo: 'DIA_FIXO', numero: 15 },
      cartaoId: 'k-1',
    });

    await userEvent.click(screen.getByRole('link', { name: 'Editar Netflix' }));
    await userEvent.click(await screen.findByRole('radio', { name: 'Uma conta' }));
    await userEvent.selectOptions(screen.getByLabelText('Conta'), 'c-2');
    await salvar('Salvar recorrência');
    await naLista();
    expect(corpos[ROTAS_RECORRENCIAS.recorrencia('r-n')]).toMatchObject({ contaId: 'c-2' });
    expect(corpos[ROTAS_RECORRENCIAS.recorrencia('r-n')]).not.toHaveProperty('cartaoId');
  });

  it('cartão arquivado continua escolhido na edição, com aviso na lista', async () => {
    const arquivada = { ...netflix, cartao: { id: 'k-9', nome: 'Antigo', arquivado: true } };
    backend({ ativas: [arquivada] });
    renderComApp(<App />, { rota: '/recorrencias' });

    const linha = (await screen.findByRole('list', { name: 'Recorrências' })).querySelector('li')!;
    expect(linha).toHaveTextContent('Antigo');
    expect(linha).toHaveTextContent('Cartão arquivado. Escolha outro.');

    await userEvent.click(within(linha).getByRole('link', { name: 'Editar Netflix' }));
    expect(await screen.findByLabelText('Cartão')).toHaveValue('k-9');
    expect(screen.getByRole('option', { name: 'Antigo (arquivado)' })).toBeInTheDocument();
  });

  it('a lista junta as de conta e as de cartão', async () => {
    backend({ ativas: [recorrenciaFalsa(), netflix] });
    renderComApp(<App />, { rota: '/recorrencias' });

    const [aluguel, nf] = within(
      await screen.findByRole('list', { name: 'Recorrências' }),
    ).getAllByRole('listitem');
    expect(aluguel).toHaveTextContent('todo dia 10 · Nubank');
    expect(nf).toHaveTextContent('todo dia 15 · Roxo');
  });
});

describe('confirmar no cartão', () => {
  const previsto = previstoFalso({
    recorrenciaId: 'r-n',
    nome: 'Netflix',
    mesReferencia: mesPassado,
    situacao: 'ATRASADO',
    data: `${mesPassado}-15`,
    valor: '-55.90',
    conta: null,
    cartao: { id: 'k-1', nome: 'Roxo', arquivado: false },
  });
  const urlConfirmar = ROTAS_RECORRENCIAS.previsto('r-n', mesPassado, 'confirmar');
  const destino = (mesReferencia: string, situacao = 'ABERTA') => ({
    mesReferencia,
    fechamento: `${mesReferencia}-05`,
    vencimento: `${mesReferencia}-11`,
    situacao,
  });

  function comPrevisto(dados: Partial<typeof previsto> = {}, extras = {}) {
    return backend({
      previstos: { [mes]: { atrasados: [{ ...previsto, ...dados }], doMes: [] } },
      extras: {
        [ROTAS_CARTOES.faturaDaCompra('k-1', `${mesPassado}-15`)]: () =>
          Response.json({ sugerida: destino(mes), opcoes: [destino(mes)] }),
        [urlConfirmar]: () => Response.json({}, { status: 201 }),
        ...extras,
      },
    });
  }

  const abrir = async () => {
    renderComApp(<App />, { rota: '/recorrencias' });
    const atrasados = await screen.findByRole('list', { name: 'Atrasados' });
    await userEvent.click(within(atrasados).getByRole('button', { name: 'Confirmar na fatura' }));
    return within(screen.getByRole('dialog', { name: 'Confirmar na fatura: Netflix' }));
  };

  it('mostra a fatura, não pergunta do saldo e envia o cartão', async () => {
    const { corpos } = comPrevisto();
    const dialogo = await abrir();

    expect(
      dialogo.getByText('Confirmar cria uma compra na fatura. O saldo só muda quando você pagar.'),
    ).toBeInTheDocument();
    expect(await dialogo.findByText(/Vai para a fatura de/)).toBeInTheDocument();
    expect(dialogo.queryByRole('radio')).not.toBeInTheDocument();
    expect(dialogo.queryByLabelText('Conta')).not.toBeInTheDocument();
    expect(dialogo.getByLabelText('Cartão')).toHaveValue('k-1');
    await dialogo.findByRole('option', { name: 'Cartão Inter' });
    await userEvent.selectOptions(dialogo.getByLabelText('Cartão'), 'k-2');
    await userEvent.click(dialogo.getByRole('button', { name: 'Confirmar na fatura' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(corpos[urlConfirmar]).toEqual({
      valor: '-55.90',
      data: `${mesPassado}-15`,
      cartaoId: 'k-2',
    });
  });

  it('fatura paga: avisa antes, e a recusa da API fica dentro do diálogo', async () => {
    const recusa = 'A fatura de 01/2027 já foi paga, e as compras dela não mudam.';
    comPrevisto(
      {},
      {
        [ROTAS_CARTOES.faturaDaCompra('k-1', `${mesPassado}-15`)]: () =>
          Response.json({ sugerida: destino(mes, 'PAGA'), opcoes: [] }),
        [urlConfirmar]: () => erroJson(422, recusa),
      },
    );
    const dialogo = await abrir();

    expect(await dialogo.findByText(/que não recebe mais compras/)).toBeInTheDocument();
    await userEvent.click(dialogo.getByRole('button', { name: 'Confirmar na fatura' }));
    expect(await dialogo.findByRole('alert')).toHaveTextContent(recusa);
  });

  it('cartão arquivado vem vazio e obriga a escolher outro', async () => {
    const { corpos } = comPrevisto({ cartao: { id: 'k-9', nome: 'Antigo', arquivado: true } });
    const dialogo = await abrir();

    expect(dialogo.getByLabelText('Cartão')).toHaveValue('');
    expect(dialogo.getByText('O cartão Antigo está arquivado. Escolha outro.')).toBeInTheDocument();
    await userEvent.click(dialogo.getByRole('button', { name: 'Confirmar na fatura' }));
    expect(await dialogo.findByText('Escolha o cartão.')).toBeInTheDocument();
    expect(corpos).toEqual({});
  });

  it('confirmado no cartão aparece "Na fatura"', async () => {
    backend({
      previstos: {
        [mes]: {
          atrasados: [],
          doMes: [{ ...previsto, mesReferencia: mes, situacao: 'CONFIRMADO', compraId: 'co-1' }],
        },
      },
    });
    renderComApp(<App />, { rota: '/recorrencias' });

    expect(await screen.findByText('Na fatura')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Confirmar na fatura' })).not.toBeInTheDocument();
  });

  it('o previsto não confirmado sugere hoje', async () => {
    comPrevisto({ situacao: 'PREVISTO', data: '2999-01-15' });
    const dialogo = await abrir();
    expect(dialogo.getByLabelText('Data')).toHaveValue(hojeIso());
  });
});
