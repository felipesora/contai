import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CONTAS, ROTAS_RECORRENCIAS } from '@/api/rotas';
import {
  backendRecorrencias,
  categoriaFalsa,
  contaFalsa,
  porMetodo,
  recorrenciaFalsa,
} from '@/features/recorrencia/test/backendRecorrencias';
import { mesAtual, somarMeses } from '@/lib/mes';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const nubank = contaFalsa({ id: 'c-1', nome: 'Nubank' });
const itau = contaFalsa({ id: 'c-2', nome: 'Itaú' });
const moradia = categoriaFalsa({ id: 'cat-m', nome: 'Moradia' });
const trabalho = categoriaFalsa({ id: 'cat-t', nome: 'Trabalho', tipo: 'RECEITA' });

/** Backend que aceita o POST e devolve uma recorrência qualquer; o teste confere o corpo enviado. */
function backendQueCria(contas = [nubank]) {
  return backendRecorrencias({
    contas,
    categorias: [moradia, trabalho],
    extras: {
      [ROTAS_RECORRENCIAS.recorrencias]: porMetodo({
        GET: () => Response.json([]),
        POST: () => Response.json(recorrenciaFalsa(), { status: 201 }),
      }),
    },
  });
}

async function preencher(nome: string, valor: string) {
  await userEvent.type(await screen.findByLabelText('Nome'), nome);
  await userEvent.type(screen.getByLabelText('Valor'), valor);
}

const salvar = () => userEvent.click(screen.getByRole('button', { name: 'Criar recorrência' }));

describe('NovaRecorrencia', () => {
  it('cria mensal no dia fixo: despesa negativa, conta única já escolhida e início no mês atual', async () => {
    const { corpos } = backendQueCria();
    renderComApp(<App />, { rota: '/recorrencias/nova' });

    await preencher('Aluguel', '1.500,00');
    expect(screen.getByLabelText('Conta')).toHaveValue('c-1');
    expect(screen.getByLabelText('Início')).toHaveValue(mesAtual());
    expect(
      screen.getByText('Se o deste mês já foi lançado, comece no mês que vem.'),
    ).toBeInTheDocument();
    await screen.findByRole('option', { name: 'Moradia' });
    await userEvent.selectOptions(screen.getByLabelText('Categoria'), 'cat-m');
    await userEvent.type(screen.getByLabelText('Dia do mês'), '10');
    await salvar();

    expect(await screen.findByRole('heading', { name: 'Recorrências' })).toBeInTheDocument();
    expect(corpos[ROTAS_RECORRENCIAS.recorrencias]).toEqual({
      nome: 'Aluguel',
      tipo: 'DESPESA',
      valor: '-1500.00',
      contaId: 'c-1',
      categoriaId: 'cat-m',
      frequencia: 'MENSAL',
      mesDoAno: null,
      regra: { tipo: 'DIA_FIXO', numero: 10 },
      inicio: mesAtual(),
    });
  });

  it('cria receita mensal no 5º dia útil, começando no mês que vem', async () => {
    const { corpos } = backendQueCria();
    renderComApp(<App />, { rota: '/recorrencias/nova' });

    await userEvent.click(await screen.findByRole('radio', { name: 'Receita' }));
    await preencher('Salário', '4000');
    await userEvent.click(screen.getByRole('radio', { name: /dia útil/ }));
    await userEvent.type(screen.getByLabelText('Qual dia útil'), '5');
    await userEvent.selectOptions(screen.getByLabelText('Início'), somarMeses(mesAtual(), 1));
    await salvar();

    await screen.findByRole('heading', { name: 'Recorrências' });
    expect(corpos[ROTAS_RECORRENCIAS.recorrencias]).toMatchObject({
      tipo: 'RECEITA',
      valor: '4000.00',
      categoriaId: null,
      regra: { tipo: 'DIA_UTIL', numero: 5 },
      inicio: somarMeses(mesAtual(), 1),
    });
  });

  it('cria no último dia do mês, sem número', async () => {
    const { corpos } = backendQueCria();
    renderComApp(<App />, { rota: '/recorrencias/nova' });

    await userEvent.click(await screen.findByRole('radio', { name: 'Receita' }));
    await preencher('Bônus', '300');
    await userEvent.click(screen.getByRole('radio', { name: 'No último dia do mês' }));
    expect(screen.queryByLabelText('Dia do mês')).not.toBeInTheDocument();
    await salvar();

    await screen.findByRole('heading', { name: 'Recorrências' });
    expect(corpos[ROTAS_RECORRENCIAS.recorrencias]).toMatchObject({
      regra: { tipo: 'ULTIMO_DIA', numero: null },
    });
  });

  it('cria anual com o mês do ano', async () => {
    const { corpos } = backendQueCria();
    renderComApp(<App />, { rota: '/recorrencias/nova' });

    await preencher('IPVA', '2.345,67');
    expect(screen.queryByLabelText('Mês do ano')).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole('radio', { name: 'Todo ano' }));
    await userEvent.selectOptions(screen.getByLabelText('Mês do ano'), '1');
    await userEvent.type(screen.getByLabelText('Dia do mês'), '15');
    await salvar();

    await screen.findByRole('heading', { name: 'Recorrências' });
    expect(corpos[ROTAS_RECORRENCIAS.recorrencias]).toMatchObject({
      valor: '-2345.67',
      frequencia: 'ANUAL',
      mesDoAno: 1,
      regra: { tipo: 'DIA_FIXO', numero: 15 },
    });
  });

  it('trocar o tipo limpa a categoria e muda a frase do ajuste', async () => {
    backendQueCria();
    renderComApp(<App />, { rota: '/recorrencias/nova' });

    const categoria = await screen.findByLabelText('Categoria');
    await screen.findByRole('option', { name: 'Moradia' });
    await userEvent.selectOptions(categoria, 'cat-m');
    expect(
      screen.getByText('Se cair em dia sem banco, passa para o próximo dia útil.'),
    ).toBeInTheDocument();

    await userEvent.click(screen.getByRole('radio', { name: 'Receita' }));
    expect(categoria).toHaveValue('');
    expect(screen.getByText('Se cair em dia sem banco, antecipa.')).toBeInTheDocument();

    await userEvent.click(screen.getByRole('radio', { name: /dia útil/ }));
    expect(screen.getByText('Sábado conta como dia útil.')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('radio', { name: 'Despesa' }));
    expect(screen.getByText('Sábado não conta como dia útil.')).toBeInTheDocument();
  });

  it('com mais de uma conta, nenhuma vem escolhida', async () => {
    backendQueCria([nubank, itau]);
    renderComApp(<App />, { rota: '/recorrencias/nova' });

    await preencher('Aluguel', '1500');
    await userEvent.type(screen.getByLabelText('Dia do mês'), '10');
    expect(screen.getByLabelText('Conta')).toHaveValue('');
    await salvar();

    expect(await screen.findByText('Escolha a conta.')).toBeInTheDocument();
  });

  it('valida o dia antes de enviar', async () => {
    const { fetchMock } = backendQueCria();
    renderComApp(<App />, { rota: '/recorrencias/nova' });

    await preencher('Aluguel', '1500');
    await userEvent.type(screen.getByLabelText('Dia do mês'), '32');
    await salvar();

    expect(await screen.findByText('Informe um dia de 1 a 31.')).toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'POST')).toBe(false);
  });

  it('mostra a mensagem da API quando ela recusa', async () => {
    backendRecorrencias({
      contas: [nubank],
      extras: {
        [ROTAS_RECORRENCIAS.recorrencias]: porMetodo({
          POST: () =>
            erroJson(422, 'A conta Nubank está arquivada. Desarquive-a para usar de novo.'),
        }),
      },
    });
    renderComApp(<App />, { rota: '/recorrencias/nova' });

    await preencher('Aluguel', '1500');
    await userEvent.type(screen.getByLabelText('Dia do mês'), '10');
    await salvar();

    expect(await screen.findByRole('alert')).toHaveTextContent('A conta Nubank está arquivada.');
  });

  it('sem nenhuma conta, convida a criar a primeira', async () => {
    backendRecorrencias();
    renderComApp(<App />, { rota: '/recorrencias/nova' });

    expect(await screen.findByRole('link', { name: 'Criar a primeira conta' })).toHaveAttribute(
      'href',
      '/contas/nova',
    );
    expect(screen.queryByLabelText('Nome')).not.toBeInTheDocument();
  });

  it('mostra erro com "Tentar de novo" quando as contas não carregam', async () => {
    backendRecorrencias({ extras: { [ROTAS_CONTAS.contas]: () => erroJson(500, 'Erro interno') } });
    renderComApp(<App />, { rota: '/recorrencias/nova' });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível carregar as contas',
    );
    expect(screen.getByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });
});
