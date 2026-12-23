import { act, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CARTOES } from '@/api/rotas';
import type { Parcelada, Parceladas } from '@/features/cartao/api/faturas';
import { backendCartoes, cartaoFalso } from '@/features/cartao/test/backendCartoes';
import { backendFatura, faturaCompleta, itemFalso } from '@/features/cartao/test/backendFatura';
import { ocultarValores } from '@/lib/valoresOcultos';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => {
  vi.restoreAllMocks();
  act(() => ocultarValores(false));
});

const ROTA = ROTAS_CARTOES.parceladas('k-1');

const violao: Parcelada = {
  compraId: 'co-1',
  descricao: 'Violão',
  data: '2026-12-15',
  categoria: { id: 'cat-1', nome: 'Compras pessoais' },
  valorDaCompra: '-600.00',
  parcelas: 3,
  parcelasAnteriores: 0,
  parcelasRestantes: 3,
  valorRestante: '-600.00',
  proximaFatura: '2027-01',
  valorDaProximaParcela: '-200.00',
  ultimaFatura: '2027-03',
};
const fone: Parcelada = {
  ...violao,
  compraId: 'co-2',
  descricao: null,
  categoria: null,
  valorDaCompra: '-150.00',
  parcelasRestantes: 1,
  valorRestante: '-50.00',
  valorDaProximaParcela: '-50.00',
  ultimaFatura: '2027-01',
};
const DUAS: Parceladas = { totalRestante: '-650.00', compras: [fone, violao] };
const VAZIA: Parceladas = { totalRestante: '0.00', compras: [] };

const backend = (
  lista: () => Response = () => Response.json(DUAS),
  dados: Parameters<typeof backendFatura>[0] = {},
) => backendFatura({ ...dados, extras: { [ROTA]: lista, ...dados.extras } });

const abrir = () => renderComApp(<App />, { rota: '/cartoes/k-1/parceladas' });
const linhas = async () =>
  within(await screen.findByRole('list', { name: 'Compras parceladas' })).getAllByRole('listitem');
const total = () => screen.findByTestId('total-das-parceladas');
const voltar = () => userEvent.click(screen.getByRole('link', { name: '← Voltar' }));
const naTela = () => screen.findByRole('heading', { name: 'Compras parceladas' });
const CADASTRAR = { name: 'Cadastrar parcelada em andamento' };

describe('Parceladas', () => {
  it('mostra o total e quanto falta em cada compra, no singular e no plural', async () => {
    backend();
    abrir();

    expect(await total()).toHaveTextContent(/^Falta pagar R\$\s650,00 em 2 compras$/);
    expect(screen.getByText('Os estornos não são descontados aqui.')).toBeInTheDocument();
    const [primeira, segunda] = await linhas();
    expect(primeira).toHaveTextContent('Compra');
    expect(primeira).toHaveTextContent('Sem categoria');
    expect(primeira).toHaveTextContent(/Falta 1 parcela · na fatura de janeiro, R\$\s50,00/);
    expect(primeira).toHaveTextContent('Termina em janeiro de 2027');
    expect(segunda).toHaveTextContent('Compras pessoais');
    expect(segunda).toHaveTextContent(
      /Faltam 3 parcelas · próxima na fatura de janeiro, R\$\s200,00/,
    );
    expect(segunda).toHaveTextContent('Termina em março de 2027');
    // Quanto falta, sem sinal e sem vermelho
    expect(within(segunda).getByText(/^R\$\s600,00$/)).not.toHaveClass('text-erro');
  });

  it('cadastrada em andamento, diz de quantas', async () => {
    const curso = { ...fone, parcelas: 1, parcelasAnteriores: 2 };
    const geladeira = { ...violao, parcelas: 5, parcelasAnteriores: 5 };
    backend(() => Response.json({ totalRestante: '-650.00', compras: [curso, geladeira] }));
    abrir();
    const [primeira, segunda] = await linhas();
    expect(primeira).toHaveTextContent('Falta 1 de 3 parcelas · na fatura de janeiro');
    expect(segunda).toHaveTextContent('Faltam 3 de 10 parcelas · próxima na fatura de janeiro');
  });

  it('uma compra só', async () => {
    backend(() => Response.json({ totalRestante: '-50.00', compras: [fone] }));
    abrir();
    expect(await total()).toHaveTextContent(/^Falta pagar R\$\s50,00 em 1 compra$/);
  });

  it('com os valores ocultos, nenhum valor aparece', async () => {
    backend();
    abrir();
    await total();
    act(() => ocultarValores(true));

    for (const linha of await linhas()) expect(linha).not.toHaveTextContent(/\d,\d\d/);
    expect(await total()).not.toHaveTextContent(/\d,\d\d/);
  });

  it('a compra abre a fatura da próxima parcela, e o Voltar traz de volta', async () => {
    backend(undefined, {
      faturas: [faturaCompleta({ itens: [itemFalso({ descricao: 'Violão', parcelas: 3 })] })],
    });
    abrir();

    await userEvent.click(await screen.findByRole('link', { name: 'Violão' }));
    expect(
      await screen.findByRole('heading', { name: 'Fatura de janeiro de 2027' }),
    ).toBeInTheDocument();
    await voltar();
    expect(await naTela()).toBeInTheDocument();
  });

  it('vazia: leva a cadastrar uma em andamento, e o Voltar de lá traz de volta', async () => {
    backend(() => Response.json(VAZIA));
    abrir();

    expect(
      await screen.findByText('Nenhuma compra parcelada em andamento neste cartão.'),
    ).toBeInTheDocument();
    await userEvent.click(screen.getByRole('link', CADASTRAR));
    await screen.findByRole('heading', { name: 'Compra parcelada em andamento' });
    await voltar();
    expect(await naTela()).toBeInTheDocument();
  });

  it('erro, com "Tentar de novo"', async () => {
    let falhar = true;
    backend(() => (falhar ? erroJson(500, 'Fora do ar') : Response.json(DUAS)));
    abrir();

    expect(
      await screen.findByText(/Não foi possível carregar as compras parceladas/),
    ).toBeInTheDocument();
    falhar = false;
    await userEvent.click(screen.getByRole('button', { name: 'Tentar de novo' }));
    expect(await linhas()).toHaveLength(2);
  });
});

describe('o link "Compras parceladas"', () => {
  it('na lista de cartões, e o Voltar leva para ela', async () => {
    backend();
    renderComApp(<App />, { rota: '/cartoes' });

    await userEvent.click(
      await screen.findByRole('link', { name: 'Compras parceladas de Nubank' }),
    );
    expect(await linhas()).toHaveLength(2);
    await voltar();
    expect(await screen.findByRole('heading', { name: 'Cartões' })).toBeInTheDocument();
  });

  it('na fatura, e o Voltar leva para o mesmo mês', async () => {
    backend(undefined, {
      faturas: [faturaCompleta(), faturaCompleta({ mesReferencia: '2027-02' })],
    });
    renderComApp(<App />, { rota: '/cartoes/k-1?fatura=2027-02' });

    await userEvent.click(await screen.findByRole('link', { name: 'Compras parceladas' }));
    await naTela();
    await voltar();
    expect(
      await screen.findByRole('heading', { name: 'Fatura de fevereiro de 2027' }),
    ).toBeInTheDocument();
  });

  it('com o cartão arquivado, só consulta: não oferece cadastrar', async () => {
    backendCartoes({
      arquivados: [cartaoFalso({ arquivado: true })],
      extras: {
        [ROTA]: () => Response.json(DUAS),
        [ROTAS_CARTOES.faturas('k-1')]: () => Response.json([]),
        [ROTAS_CARTOES.fatura('k-1', '2027-01')]: () => Response.json(faturaCompleta()),
      },
    });
    renderComApp(<App />, { rota: '/cartoes/k-1' });

    await userEvent.click(await screen.findByRole('link', { name: 'Compras parceladas' }));
    expect(await linhas()).toHaveLength(2);
    expect(screen.queryByRole('link', CADASTRAR)).not.toBeInTheDocument();
  });
});
