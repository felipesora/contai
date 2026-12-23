import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CARTOES } from '@/api/rotas';
import { backendFatura, faturaCompleta, itemFalso } from '@/features/cartao/test/backendFatura';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const abrir = (busca = '') => renderComApp(<App />, { rota: `/cartoes/k-1${busca}` });
const titulo = (mes: string) => screen.findByRole('heading', { name: `Fatura de ${mes}` });
const itens = () => screen.findByRole('list', { name: 'Compras da fatura' });

const dezembro = faturaCompleta({
  mesReferencia: '2026-12',
  situacao: 'PAGA',
  total: '-100.00',
  pagamento: {
    lancamentoId: 'l-1',
    data: '2026-12-18',
    conta: { id: 'c-1', nome: 'Inter', arquivada: false },
  },
  itens: [itemFalso({ primeiraFatura: '2026-12' })],
});

const CATEGORIA = `PATCH ${ROTAS_CARTOES.categoriaDaCompra('co-1')}`;
const EXCLUIR = `DELETE ${ROTAS_CARTOES.compra('co-1')}`;
const DATAS = `PUT ${ROTAS_CARTOES.datasDaFatura('k-1', '2027-01')}`;

describe('FaturaDoCartao', () => {
  it('sem o parâmetro abre a atual, e as setas param na primeira e na última', async () => {
    backendFatura({ faturas: [dezembro, faturaCompleta()] });
    abrir();

    await titulo('janeiro de 2027');
    expect(await screen.findByText('Nenhuma compra nesta fatura.')).toBeInTheDocument();
    await waitFor(() =>
      expect(screen.getByRole('button', { name: 'Próxima fatura' })).toBeDisabled(),
    );

    await userEvent.click(screen.getByRole('button', { name: 'Fatura anterior' }));
    await titulo('dezembro de 2026');
    expect(await screen.findByText('Paga em 18/12/2026')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Fatura anterior' })).toBeDisabled();
  });

  it('abre a fatura da URL, sem o seletor de mês do topo: a fatura tem as setas dela', async () => {
    backendFatura({ faturas: [dezembro, faturaCompleta()] });
    abrir('?fatura=2026-12');

    await titulo('dezembro de 2026');
    expect(screen.queryByRole('button', { name: 'Próximo mês' })).not.toBeInTheDocument();
  });

  it('com o fechamento ajustado, diz para onde vão as compras a partir dele', async () => {
    backendFatura({ faturas: [faturaCompleta({ fechamentoAjustado: true })] });
    renderComApp(<App />, { rota: '/cartoes/k-1?fatura=2027-01' });

    expect(
      await screen.findByText(
        'Fechamento ajustado: compras a partir de 11/01/2027 vão para a próxima fatura.',
      ),
    ).toBeInTheDocument();
  });

  it('mostra datas, total, parcela e estorno', async () => {
    backendFatura({
      faturas: [
        faturaCompleta({
          vencimentoAjustado: true,
          total: '-70.00',
          itens: [
            itemFalso({
              compraId: 'co-2',
              tipo: 'ESTORNO',
              descricao: null,
              valor: '30.00',
              valorDaCompra: '30.00',
            }),
            itemFalso({ parcela: 2, parcelas: 3, valorDaCompra: '-300.00' }),
          ],
        }),
      ],
    });
    abrir();

    const [estorno, compra] = within(await itens()).getAllByRole('listitem');
    expect(screen.getByTestId('total-da-fatura')).toHaveTextContent(/^R\$\s70,00$/);
    expect(screen.getByText(/Vencimento: 18\/01\/2027 \(ajustado\)/)).toBeInTheDocument();
    expect(estorno).toHaveTextContent(/\+R\$\s30,00/);
    expect(estorno).toHaveTextContent('15/12/2026 · Estorno');
    expect(compra).toHaveTextContent('Mercado');
    expect(compra).toHaveTextContent('2 de 3');
    expect(within(compra).getByText(/^R\$\s100,00$/)).not.toHaveClass('text-erro');
    expect(
      within(estorno).queryByRole('link', { name: /Registrar estorno/ }),
    ).not.toBeInTheDocument();
  });

  it.each(['FUTURA', 'ABERTA', 'FECHADA', 'ATRASADA', 'SEM_COBRANCA'] as const)(
    '%s: dá para editar, excluir, estornar e ajustar datas',
    async (situacao) => {
      backendFatura({ faturas: [faturaCompleta({ situacao, itens: [itemFalso()] })] });
      abrir();

      expect(await screen.findByRole('link', { name: 'Editar Mercado' })).toHaveAttribute(
        'href',
        '/cartoes/k-1/compras/co-1/editar?fatura=2027-01',
      );
      expect(screen.getByRole('button', { name: 'Excluir Mercado' })).toBeInTheDocument();
      expect(
        screen.getByRole('link', { name: 'Registrar estorno de Mercado' }),
      ).toBeInTheDocument();
      expect(screen.getByRole('button', { name: 'Ajustar datas' })).toBeInTheDocument();
    },
  );

  it('paga: só a categoria muda, e a tela explica', async () => {
    const { corpos } = backendFatura({
      faturas: [dezembro],
      escritas: { [CATEGORIA]: () => Response.json({}) },
    });
    abrir('?fatura=2026-12');

    expect(await screen.findByRole('note')).toHaveTextContent(
      'Para mudar esta fatura, exclua o pagamento em Lançamentos.',
    );
    expect(screen.queryByRole('link', { name: 'Editar Mercado' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Excluir Mercado' })).not.toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /Registrar estorno/ })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Ajustar datas' })).not.toBeInTheDocument();

    // A categoria é uma etiqueta, como em Lançamentos: o seletor só aparece ao clicar
    expect(screen.queryByRole('combobox')).not.toBeInTheDocument();
    await userEvent.click(
      await screen.findByRole('button', { name: 'Categoria de Mercado: Sem categoria. Trocar' }),
    );
    await userEvent.selectOptions(
      screen.getByRole('combobox', { name: 'Categoria de Mercado' }),
      'cat-2',
    );
    await waitFor(() => expect(corpos[CATEGORIA]).toEqual({ categoriaId: 'cat-2' }));
    expect(screen.queryByRole('option', { name: 'Salário' })).not.toBeInTheDocument();
  });

  it('compra com parcela em outra fatura, já paga: não edita nem exclui, mas aceita estorno', async () => {
    const parcelada = itemFalso({ primeiraFatura: '2026-12', parcela: 2, parcelas: 2 });
    backendFatura({ faturas: [dezembro, faturaCompleta({ itens: [parcelada] })] });
    abrir();

    expect(await screen.findByText(/Tem parcela em fatura paga/)).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Editar Mercado' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Excluir Mercado' })).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Registrar estorno de Mercado' })).toBeInTheDocument();
  });

  it('o crédito da anterior aparece numa linha sem ações, e o total diz para onde vai a sobra', async () => {
    const coberta = {
      situacao: 'SEM_COBRANCA',
      creditoAnterior: '130.00',
      total: '30.00',
      itens: [itemFalso()],
    } as const;
    backendFatura({ faturas: [faturaCompleta({ ...coberta, itens: [...coberta.itens] })] });
    abrir();

    const [credito, compra] = within(await itens()).getAllByRole('listitem');
    expect(credito).toHaveTextContent('Crédito da fatura de dezembro de 2026');
    expect(credito).toHaveTextContent(/\+R\$\s130,00/);
    expect(within(credito).queryByRole('link')).not.toBeInTheDocument();
    expect(within(credito).queryByRole('button')).not.toBeInTheDocument();
    expect(compra).toHaveTextContent('Mercado');
    expect(screen.getByTestId('total-da-fatura')).toHaveTextContent(/R\$\s30,00 a seu favor/);
    expect(
      screen.getByText(
        'O crédito da fatura anterior cobriu esta. Esse valor abate a próxima fatura.',
      ),
    ).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Pagar fatura' })).not.toBeInTheDocument();
  });

  it('sem compras, o crédito aparece mesmo assim', async () => {
    backendFatura({ faturas: [faturaCompleta({ creditoAnterior: '30.00', total: '30.00' })] });
    abrir();

    expect(within(await itens()).getAllByRole('listitem')).toHaveLength(1);
    expect(screen.getByText('Nenhuma compra nesta fatura.')).toBeInTheDocument();
  });

  it('sem crédito, não tem linha nem aviso', async () => {
    backendFatura({ faturas: [faturaCompleta({ itens: [itemFalso()] })] });
    abrir();

    expect(within(await itens()).getAllByRole('listitem')).toHaveLength(1);
    expect(screen.queryByText(/crédito|abate/i)).not.toBeInTheDocument();
  });

  it('quitada junto com uma paga: só a categoria muda, e a tela leva à paga', async () => {
    const quitada = faturaCompleta({
      mesReferencia: '2026-11',
      situacao: 'SEM_COBRANCA',
      total: '20.00',
      quitadaNaFatura: '2026-12',
      itens: [itemFalso({ primeiraFatura: '2026-11' })],
    });
    backendFatura({ faturas: [quitada, dezembro] });
    abrir('?fatura=2026-11');

    const nota = await screen.findByRole('note');
    expect(nota).toHaveTextContent(
      'Esta fatura foi quitada junto com a de dezembro de 2026, que já foi paga.',
    );
    expect(screen.queryByRole('link', { name: 'Editar Mercado' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Excluir Mercado' })).not.toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /Registrar estorno/ })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Ajustar datas' })).not.toBeInTheDocument();
    expect(
      await screen.findByRole('button', { name: 'Categoria de Mercado: Sem categoria. Trocar' }),
    ).toBeInTheDocument();

    await userEvent.click(within(nota).getByRole('link', { name: 'dezembro de 2026' }));
    await titulo('dezembro de 2026');
  });

  it('excluir uma parcelada avisa quantas parcelas saem e de quais faturas', async () => {
    const item = itemFalso({ parcela: 1, parcelas: 3, valorDaCompra: '-300.00' });
    const fatura = faturaCompleta({ itens: [item] });
    backendFatura({
      faturas: [fatura],
      escritas: {
        [EXCLUIR]: () => {
          fatura.itens = [];
          return new Response(null, { status: 204 });
        },
      },
    });
    abrir();

    await userEvent.click(await screen.findByRole('button', { name: 'Excluir Mercado' }));
    const dialogo = within(screen.getByRole('dialog', { name: 'Excluir compra' }));
    expect(
      dialogo.getByText('As 3 parcelas saem, das faturas de janeiro de 2027 a março de 2027.'),
    ).toBeInTheDocument();
    await userEvent.click(dialogo.getByRole('button', { name: 'Excluir' }));

    expect(await screen.findByText('Nenhuma compra nesta fatura.')).toBeInTheDocument();
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(screen.getByText('Compra excluída.')).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Compras da fatura' })).toHaveFocus();
  });

  it('ajustar o vencimento não transforma o fechamento da regra em ajuste', async () => {
    const { corpos } = backendFatura({ escritas: { [DATAS]: () => Response.json({}) } });
    abrir();

    await userEvent.click(await screen.findByRole('button', { name: 'Ajustar datas' }));
    expect(
      screen.queryByRole('button', { name: 'Voltar para a data da regra' }),
    ).not.toBeInTheDocument();
    const vencimento = screen.getByLabelText('Vencimento');
    await userEvent.clear(vencimento);
    await userEvent.type(vencimento, '2027-01-20');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar datas' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(corpos[DATAS]).toEqual({ fechamento: null, vencimento: '2027-01-20' });
    expect(screen.getByText('Datas da fatura alteradas.')).toBeInTheDocument();
  });

  it('volta para a data da regra, e o erro da API fica dentro do diálogo', async () => {
    const mensagem = 'O fechamento não pode ser depois do vencimento.';
    const { corpos } = backendFatura({
      faturas: [faturaCompleta({ fechamentoAjustado: true })],
      escritas: { [DATAS]: () => erroJson(422, mensagem) },
    });
    abrir();

    await userEvent.click(await screen.findByRole('button', { name: 'Ajustar datas' }));
    const dialogo = within(screen.getByRole('dialog', { name: 'Ajustar datas' }));
    await userEvent.click(dialogo.getByRole('button', { name: 'Voltar para a data da regra' }));

    expect(await dialogo.findByText(mensagem)).toBeInTheDocument();
    expect(corpos[DATAS]).toEqual({ fechamento: null, vencimento: null });
  });

  it('carregando e erro com "Tentar de novo"', async () => {
    let falhar = true;
    backendFatura({
      extras: {
        [ROTAS_CARTOES.fatura('k-1', '2027-01')]: () =>
          falhar ? erroJson(500, 'Fora do ar') : Response.json(faturaCompleta()),
      },
    });
    abrir();

    expect(await screen.findByText('Carregando fatura…')).toBeInTheDocument();
    const tentar = await screen.findByRole('button', { name: 'Tentar de novo' });
    falhar = false;
    await userEvent.click(tentar);
    expect(await screen.findByText('Nenhuma compra nesta fatura.')).toBeInTheDocument();
  });

  it('mês antes da primeira fatura leva para a atual; cartão inexistente, para a lista', async () => {
    backendFatura();
    const { unmount } = abrir('?fatura=2020-01');
    expect(await screen.findByRole('link', { name: 'Ver a fatura atual' })).toHaveAttribute(
      'href',
      '/cartoes/k-1',
    );
    unmount();

    renderComApp(<App />, { rota: '/cartoes/outro' });
    expect(await screen.findByText(/Cartão não encontrado/)).toBeInTheDocument();
  });
});
