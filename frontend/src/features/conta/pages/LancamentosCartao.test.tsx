import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CARTOES, ROTAS_LANCAMENTOS } from '@/api/rotas';
import type { LancamentoDoMes } from '@/features/conta/api/contas';
import { backendContas, porMetodo, urlExtrato } from '@/features/conta/test/backendContas';
import {
  compraPagaFalsa,
  contaFalsa,
  itemDoMesFalso,
  lancamentoFalso,
} from '@/features/conta/test/dadosFalsos';
import { mesAtual } from '@/lib/mes';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const mes = mesAtual();
const mercado = { id: 'cat-m', nome: 'Mercado' };
const categorias = [{ ...mercado, tipo: 'DESPESA' as const, arquivada: false }];
const inter = { id: 'c-2', nome: 'Inter', arquivada: false };

const pagamento = itemDoMesFalso({
  id: 'l-p',
  tipo: 'PAGAMENTO_FATURA',
  data: `${mes}-10`,
  descricao: 'Pagamento da fatura Roxo',
  valor: '-130.00',
});
const feira = itemDoMesFalso({
  id: 'l-f',
  tipo: 'DESPESA',
  data: `${mes}-05`,
  descricao: 'Feira',
  valor: '-80.00',
  categoria: mercado,
});
const padaria = itemDoMesFalso({
  id: 'l-s',
  tipo: 'DESPESA',
  data: `${mes}-04`,
  descricao: 'Padaria',
  valor: '-20.00',
});
const comprasPagas = [
  compraPagaFalsa({
    compraId: 'co-1',
    descricao: 'Atacado',
    data: '2020-01-20',
    parcela: 2,
    parcelas: 3,
    valor: '-100.00',
    categoria: mercado,
  }),
  compraPagaFalsa({
    compraId: 'co-2',
    tipo: 'ESTORNO',
    descricao: null,
    data: '2020-01-10',
    valor: '30.00',
    categoria: mercado,
    conta: inter,
  }),
  compraPagaFalsa({ compraId: 'co-3', descricao: 'Cinema', data: '2020-01-05', valor: '-60.00' }),
];

function backend(dados: Parameters<typeof backendContas>[0] = {}) {
  return backendContas({
    contas: [contaFalsa(), contaFalsa({ id: 'c-2', nome: 'Inter' })],
    categorias,
    doMes: { [mes]: [pagamento, feira, padaria] },
    comprasPagas,
    ...dados,
  });
}

const abrir = (busca = '') => renderComApp(<App />, { rota: `/lancamentos${busca}` });
const linhas = async () =>
  within(await screen.findByRole('group', { name: 'Lançamentos do mês' })).getAllByRole('listitem');
const titulos = async () =>
  (await linhas()).map((linha) => linha.querySelector('p span, a')?.textContent);
const despesas = () => screen.getByTestId('total-despesas');

describe('pagamento de fatura em Lançamentos', () => {
  it('entra nas despesas, sem categoria e sem editar; as compras não aparecem sem filtro', async () => {
    backend();
    abrir();

    await screen.findByRole('button', { name: /^Categoria de Feira:/ });
    expect(await titulos()).toEqual(['Pagamento da fatura Roxo', 'Feira', 'Padaria']);
    const [linha] = await linhas();
    expect(linha).toHaveTextContent('Nubank');
    expect(linha).not.toHaveTextContent('categoria');
    expect(within(linha).getByText('-R$ 130,00')).toHaveClass('text-erro');
    expect(within(linha).queryByRole('button', { name: /^Categoria de/ })).not.toBeInTheDocument();
    expect(within(linha).queryByRole('link', { name: /Editar/ })).not.toBeInTheDocument();
    expect(despesas()).toHaveTextContent('-R$ 230,00');
    expect(screen.getByText(/de pagamento de fatura/)).toHaveTextContent(
      'Inclui R$ 130,00 de pagamento de fatura',
    );

    await userEvent.click(screen.getByRole('radio', { name: 'Despesa' }));
    expect(await titulos()).toContain('Pagamento da fatura Roxo');
  });

  it('excluir avisa que a fatura volta a esperar o pagamento', async () => {
    let itens: LancamentoDoMes[] = [pagamento, feira];
    backend({
      extras: {
        [ROTAS_LANCAMENTOS.doMes(mes)]: () => Response.json(itens),
        [ROTAS_LANCAMENTOS.lancamento('l-p')]: porMetodo({
          DELETE: () => {
            itens = [feira];
            return new Response(null, { status: 204 });
          },
        }),
      },
    });
    abrir();

    await userEvent.click(
      await screen.findByRole('button', { name: 'Excluir Pagamento da fatura Roxo' }),
    );
    const dialogo = within(screen.getByRole('dialog'));
    expect(dialogo.getByText('A fatura volta a esperar o pagamento.')).toBeInTheDocument();
    await userEvent.click(dialogo.getByRole('button', { name: 'Excluir' }));

    await waitFor(async () => expect(await titulos()).toEqual(['Feira']));
  });

  it('no extrato: título, sem editar, e o aviso ao excluir', async () => {
    backend({
      contas: [contaFalsa({ dataReferencia: '2020-01-01' })],
      extratos: {
        [urlExtrato('c-1', mes)]: [
          lancamentoFalso({
            id: 'l-p',
            tipo: 'PAGAMENTO_FATURA',
            data: `${mes}-10`,
            valor: '-130.00',
            descricao: 'Pagamento da fatura Roxo',
          }),
        ],
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1' });

    const lista = await screen.findByRole('group', { name: 'Lançamentos do mês' });
    expect(lista).toHaveTextContent('Pagamento da fatura Roxo');
    expect(lista).not.toHaveTextContent('Sem categoria');
    expect(within(lista).queryByRole('link')).not.toBeInTheDocument();
    await userEvent.click(within(lista).getByRole('button', { name: /Excluir/ }));
    expect(screen.getByText('A fatura volta a esperar o pagamento.')).toBeInTheDocument();
  });
});

describe('compras do cartão no filtro por categoria', () => {
  it('junta lançamento, parcela e estorno, com o total certo', async () => {
    backend();
    abrir('?categoria=cat-m');

    expect(await titulos()).toEqual(['Feira', 'Atacado', 'Estorno']);
    const [, parcela, estorno] = await linhas();
    // A data da compra é o título do dia
    expect(parcela.closest('ul')).toHaveAccessibleName('Segunda, 20 de janeiro de 2020');
    expect(parcela).toHaveTextContent('Roxo, fatura de janeiro · 2 de 3');
    expect(within(parcela).getByText('-R$ 100,00')).toHaveClass('text-erro');
    expect(within(estorno).getByText('R$ 30,00')).not.toHaveClass('text-sucesso');
    expect(within(parcela).queryByRole('button')).not.toBeInTheDocument();
    expect(within(parcela).getByRole('link')).toHaveAttribute(
      'href',
      '/cartoes/k-1?fatura=2027-01',
    );
    // 80 da feira + 100 da parcela - 30 do estorno
    expect(despesas()).toHaveTextContent('-R$ 150,00');
  });

  it('"Sem categoria" mostra as compras sem categoria, e não o pagamento', async () => {
    backend();
    abrir('?categoria=sem');

    expect(await titulos()).toEqual(['Padaria', 'Cinema']);
    expect(despesas()).toHaveTextContent('-R$ 80,00');
  });

  it('conta, tipo e busca também valem para as compras', async () => {
    backend();
    abrir('?categoria=cat-m&conta=c-2');
    expect(await titulos()).toEqual(['Estorno']);

    await userEvent.selectOptions(screen.getByLabelText('Conta'), '');
    await userEvent.type(screen.getByLabelText('Buscar na descrição'), 'ATAC');
    expect(await titulos()).toEqual(['Atacado']);
  });

  it('de receita, "Sem categoria" não traz compras', async () => {
    backend();
    abrir('?categoria=sem&tipo=RECEITA');

    expect(await screen.findByText('Nenhum lançamento com esses filtros.')).toBeInTheDocument();
  });

  it('categoria arquivada que só aparece numa compra entra no filtro', async () => {
    const antiga = { id: 'cat-a', nome: 'Antiga' };
    backend({ comprasPagas: [compraPagaFalsa({ categoria: antiga })] });
    abrir('?categoria=cat-a');

    expect(await titulos()).toEqual(['Feira no cartão']);
    expect(screen.getByRole('option', { name: 'Antiga (despesa, arquivada)' })).toBeInTheDocument();
  });

  it('sem as compras, avisa que faltam e deixa tentar de novo', async () => {
    let falhar = true;
    backend({
      extras: {
        [ROTAS_CARTOES.comprasPagas(mes)]: () =>
          falhar ? erroJson(500, 'Fora do ar') : Response.json(comprasPagas),
      },
    });
    abrir('?categoria=cat-m');

    const aviso = await screen.findByRole('alert');
    expect(aviso).toHaveTextContent('Faltam as compras do cartão');
    expect(await titulos()).toEqual(['Feira']);

    falhar = false;
    await userEvent.click(within(aviso).getByRole('button', { name: 'Tentar de novo' }));
    await waitFor(async () => expect(await titulos()).toEqual(['Feira', 'Atacado', 'Estorno']));
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('sem filtro de categoria, o erro das compras não aparece', async () => {
    backend({
      extras: { [ROTAS_CARTOES.comprasPagas(mes)]: () => erroJson(500, 'Fora do ar') },
    });
    abrir();

    expect(await titulos()).toHaveLength(3);
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });
});
