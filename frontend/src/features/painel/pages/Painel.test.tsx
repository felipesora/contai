import { act, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { DICA_CONFIRMAR_NO_CARTAO } from '@/lib/confirmarPrevisto';
import { ROTAS_CARTOES, ROTAS_INVESTIMENTOS, ROTAS_PAINEL, ROTAS_RECORRENCIAS } from '@/api/rotas';
import type { Investimento } from '@/api/investimentos';
import { produtoFalso, TOTAL } from '@/features/investimento/test/backendInvestimentos';
import type { Saldos, Vencimento } from '@/features/painel/api/painel';
import {
  backendPainel,
  buscas,
  saldosFalsos,
  vencimentoFalso,
} from '@/features/painel/test/backendPainel';
import { ultimoDiaDoMes } from '@/features/painel/lib/vencimentos';
import { hojeIso } from '@/lib/datas';
import { formatarData } from '@/lib/formatadores';
import { mesAtual, somarMeses, type Mes } from '@/lib/mes';
import { ocultarValores } from '@/lib/valoresOcultos';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => {
  vi.restoreAllMocks();
  act(() => ocultarValores(false));
});

const mes = mesAtual();
const hoje = hojeIso();

const card = (titulo: string) => screen.findByRole('region', { name: titulo });
const lista = () => screen.findByRole('list', { name: 'Próximos vencimentos' });
const linha = async (nome: string) =>
  within(await lista())
    .getAllByRole('listitem')
    .find((li) => within(li).queryByText(nome) !== null)!;

const faturaInter = vencimentoFalso({
  tipo: 'FATURA',
  nome: 'Fatura Inter',
  data: hoje,
  valor: '-350.00',
  conta: { id: 'c-1', nome: 'Nubank', arquivada: false },
  cartao: { id: 'k-1', nome: 'Inter' },
  recorrenciaId: null,
  mesReferencia: mes,
  acao: 'PAGAR',
});

/** Vencimentos que somem depois da escrita, como faria o backend depois de confirmar ou pagar. */
function backendQueEsvazia(inicial: Vencimento[], urlDaEscrita: string) {
  const estado = { vencimentos: inicial };
  const backend = backendPainel({
    vencimentos: () => Response.json(estado.vencimentos),
    extras: {
      [urlDaEscrita]: () => {
        estado.vencimentos = [];
        return Response.json({}, { status: 201 });
      },
    },
  });
  return backend;
}

describe('Painel', () => {
  it('no mês atual, os três cards, cada um dizendo de quando é', async () => {
    backendPainel();
    renderComApp(<App />);

    expect(await screen.findByRole('heading', { name: 'Painel' })).toBeInTheDocument();
    const atual = await card('Saldo atual');
    expect(atual).toHaveTextContent('R$ 1.000,00');
    expect(atual).toHaveTextContent('Hoje, sem contar investimentos');

    const previsto = await card('Saldo previsto');
    expect(previsto).toHaveTextContent('R$ 800,00');
    expect(previsto).toHaveTextContent(`Em ${formatarData(ultimoDiaDoMes(mes))}`);
    expect(previsto).toHaveTextContent('Receitas a receber');
    expect(previsto).toHaveTextContent('-R$ 400,00');
    expect(previsto).toHaveTextContent('-R$ 100,00');

    const investido = await card('Total investido');
    expect(investido).toHaveTextContent('R$ 5.000,00');
    expect(investido).toHaveTextContent('Hoje, pelo valor atual dos produtos');
    expect(investido).toHaveTextContent('+R$ 458,55 de rendimento');
    expect(within(investido).getByRole('link', { name: 'Ver investimentos' })).toHaveAttribute(
      'href',
      '/investimentos',
    );
  });

  describe('total investido', () => {
    const abrir = async (dados: Partial<Saldos>) => {
      backendPainel({ saldos: (m: Mes) => Response.json(saldosFalsos(m, dados)) });
      renderComApp(<App />);
      return card('Total investido');
    };

    it('rendimento negativo fica vermelho, com o sinal', async () => {
      const investido = await abrir({ rendimentoInvestido: '-30.00' });
      expect(investido).toHaveTextContent('-R$ 30,00 de rendimento');
      expect(within(investido).getByText('-R$ 30,00').closest('.text-erro')).not.toBeNull();
    });

    it('sem valor informado não fala de rendimento, mesmo com o produto valendo zero', async () => {
      const investido = await abrir({ totalInvestido: '0.00', rendimentoInvestido: null });
      expect(investido).not.toHaveTextContent('rendimento');
      expect(
        within(investido).getByRole('link', { name: 'Ver investimentos' }),
      ).toBeInTheDocument();
    });

    it('sem produtos, mostra zero e leva ao cadastro', async () => {
      const investido = await abrir({
        totalInvestido: '0.00',
        rendimentoInvestido: null,
        temInvestimentos: false,
      });
      expect(investido).toHaveTextContent('R$ 0,00');
      expect(investido).not.toHaveTextContent('rendimento');
      expect(
        within(investido).getByRole('link', { name: 'Cadastrar investimento' }),
      ).toHaveAttribute('href', '/investimentos/novo');
    });

    it('com os valores ocultos, não mostra números, sinal nem cor', async () => {
      const investido = await abrir({ rendimentoInvestido: '-30.00' });
      await userEvent.click(screen.getByRole('button', { name: 'Ocultar valores' }));
      expect(within(investido).getAllByText('Valor oculto')).toHaveLength(2);
      expect(investido).not.toHaveTextContent(/\d/);
      expect(investido.querySelector('.text-erro')).toBeNull();
    });

    it('informar um valor em Investimentos atualiza o card', async () => {
      const produto = { ...produtoFalso(), historico: [] };
      let investido = '2000.00';
      backendPainel({
        saldos: (m: Mes) => Response.json(saldosFalsos(m, { totalInvestido: investido })),
        extras: {
          [ROTAS_INVESTIMENTOS.investimentos]: () =>
            Response.json({ total: TOTAL, produtos: [produto] }),
          [ROTAS_INVESTIMENTOS.investimento('p-1')]: () => Response.json(produto),
          [ROTAS_INVESTIMENTOS.valores('p-1')]: () => {
            investido = '2500.00';
            return Response.json(produto);
          },
        },
      });
      renderComApp(<App />);
      const antes = await card('Total investido');
      expect(antes).toHaveTextContent('R$ 2.000,00');
      await userEvent.click(within(antes).getByRole('link', { name: 'Ver investimentos' }));
      await userEvent.click(await screen.findByRole('link', { name: /CDB 2028/ }));
      await userEvent.click(await screen.findByRole('button', { name: 'Atualizar valor' }));
      await userEvent.type(screen.getByLabelText('Quanto vale?'), '2500');
      await userEvent.click(screen.getByRole('button', { name: 'Salvar valor' }));
      await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());

      await userEvent.click(screen.getAllByRole('link', { name: 'Painel' })[0]);
      await waitFor(async () =>
        expect(await card('Total investido')).toHaveTextContent('R$ 2.500,00'),
      );
    });
  });

  it('o previsto segue o mês do topo e some em mês passado; os outros cards ficam', async () => {
    const seguinte = somarMeses(mes, 1);
    backendPainel({
      saldos: (m: Mes) =>
        Response.json(
          m < mes
            ? saldosFalsos(m, { previsto: null })
            : m === seguinte
              ? saldosFalsos(m, {
                  previsto: {
                    saldo: '-200.00',
                    receitas: '0.00',
                    despesas: '-1200.00',
                    faturas: '0.00',
                  },
                })
              : saldosFalsos(m),
        ),
    });
    renderComApp(<App />);
    expect(await card('Saldo previsto')).toHaveTextContent('R$ 800,00');

    await userEvent.click(screen.getByRole('button', { name: 'Próximo mês' }));
    await waitFor(async () => expect(await card('Saldo previsto')).toHaveTextContent('-R$ 200,00'));
    expect(await card('Saldo previsto')).toHaveTextContent(
      `Em ${formatarData(ultimoDiaDoMes(seguinte))}`,
    );

    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
    await waitFor(() =>
      expect(screen.queryByRole('region', { name: 'Saldo previsto' })).not.toBeInTheDocument(),
    );
    expect(await card('Saldo atual')).toHaveTextContent('R$ 1.000,00');
    expect(await card('Total investido')).toHaveTextContent('R$ 5.000,00');
  });

  it('ao ir para um mês passado, o previsto some já na espera, sem piscar', async () => {
    const anterior = somarMeses(mes, -1);
    let responder = () => {};
    backendPainel({
      saldos: (m: Mes) =>
        m === anterior
          ? (new Promise<Response>((resolver) => {
              responder = () => resolver(Response.json(saldosFalsos(m, { previsto: null })));
            }) as unknown as Response)
          : Response.json(saldosFalsos(m)),
    });
    renderComApp(<App />);
    expect(await card('Saldo previsto')).toHaveTextContent('R$ 800,00');

    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
    expect(screen.queryByRole('region', { name: 'Saldo previsto' })).not.toBeInTheDocument();
    expect(await card('Saldo atual')).toHaveTextContent('R$ 1.000,00');
    responder();
  });

  it('ao ir para um mês futuro, o previsto espera sem mostrar o do outro mês', async () => {
    const seguinte = somarMeses(mes, 1);
    backendPainel({
      saldos: (m: Mes) =>
        m === seguinte
          ? (new Promise<Response>(() => {}) as unknown as Response)
          : Response.json(saldosFalsos(m)),
    });
    renderComApp(<App />);
    expect(await card('Saldo previsto')).toHaveTextContent('R$ 800,00');

    await userEvent.click(screen.getByRole('button', { name: 'Próximo mês' }));
    const previsto = await card('Saldo previsto');
    expect(within(previsto).getByRole('status')).toHaveTextContent('Carregando saldo previsto…');
    expect(previsto).not.toHaveTextContent('R$ 800,00');
  });

  it('trocar o mês não busca os vencimentos de novo', async () => {
    const { fetchMock } = backendPainel({ vencimentos: [vencimentoFalso()] });
    renderComApp(<App />);
    await lista();

    await userEvent.click(screen.getByRole('button', { name: 'Próximo mês' }));
    await waitFor(() => expect(buscas(fetchMock, ROTAS_PAINEL.saldos(somarMeses(mes, 1)))).toBe(1));
    expect(buscas(fetchMock, ROTAS_PAINEL.vencimentos)).toBe(1);
  });

  it('cada linha com data, nome, conta ou cartão, valor e o botão certo', async () => {
    backendPainel({
      vencimentos: [
        vencimentoFalso({ nome: 'Aluguel', atrasado: true, data: '2026-01-10' }),
        vencimentoFalso({
          nome: 'Salário',
          movimento: 'RECEITA',
          valor: '4000.00',
          recorrenciaId: 'r-2',
        }),
        vencimentoFalso({
          nome: 'Netflix',
          atrasado: true,
          conta: null,
          cartao: { id: 'k-1', nome: 'Inter' },
          recorrenciaId: 'r-3',
        }),
        { ...faturaInter, nome: 'Fatura Roxinho', cartao: { id: 'k-2', nome: 'Roxinho' } },
        { ...faturaInter, acao: null, mesReferencia: somarMeses(mes, 1) },
      ],
    });
    renderComApp(<App />);

    const botoes = (li: HTMLElement) =>
      within(li)
        .queryAllByRole('button')
        .map((b) => b.textContent);

    const aluguel = await linha('Aluguel');
    expect(aluguel).toHaveTextContent('10/01/2026');
    expect(aluguel).toHaveTextContent('Atrasado');
    expect(aluguel).toHaveTextContent('Nubank');
    // O vermelho é só do atraso, e não da despesa
    expect(within(aluguel).getByText('-R$ 1.500,00')).not.toHaveClass('text-erro');
    expect(within(aluguel).getByText('Atrasado')).toHaveClass('text-erro');
    expect(botoes(aluguel)).toEqual(['Paguei']);

    expect(await linha('Salário')).not.toHaveTextContent('Atrasado');
    expect(botoes(await linha('Salário'))).toEqual(['Recebi']);
    expect(await linha('Netflix')).toHaveTextContent('Inter');
    // No cartão não há o que pagar: o atrasado só espera a confirmação
    expect(await linha('Netflix')).toHaveTextContent('Aguardando confirmação');
    expect(await linha('Netflix')).not.toHaveTextContent('Atrasado');
    expect(botoes(await linha('Netflix'))).toEqual(['Confirmar na fatura']);
    expect(botoes(await linha('Fatura Roxinho'))).toEqual(['Pagar fatura']);
    expect(within(await linha('Fatura Roxinho')).getByText('-R$ 350,00')).not.toHaveClass(
      'text-erro',
    );
    // Cada botão de confirmar diz o que faz, como na tela Recorrências; receita verde e com "+"
    expect(within(aluguel).getByRole('button', { name: 'Paguei' })).toHaveAttribute(
      'title',
      'Confirma que essa conta foi paga e cria o lançamento.',
    );
    expect(within(await linha('Netflix')).getByRole('button')).toHaveAttribute(
      'title',
      DICA_CONFIRMAR_NO_CARTAO,
    );
    expect(within(await linha('Salário')).getByText('+R$ 4.000,00')).toHaveClass('text-sucesso');

    // A fatura que ainda não fechou aparece, mas sem botão
    expect(botoes(await linha('Fatura Inter'))).toEqual([]);
    expect(screen.getByRole('link', { name: 'Fatura Inter' })).toHaveAttribute(
      'href',
      `/cartoes/k-1?fatura=${somarMeses(mes, 1)}`,
    );
  });

  it('a recorrência movida pela regra diz por quê', async () => {
    backendPainel({
      vencimentos: [vencimentoFalso({ data: '2027-01-11', dataDaRegra: '2027-01-10' })],
    });
    renderComApp(<App />);

    expect(await within(await lista()).findByText('(10/01/2027 é domingo)')).toBeInTheDocument();
  });

  it('o ícone é o da categoria; na fatura, o de cartão', async () => {
    backendPainel({
      vencimentos: [
        vencimentoFalso({ categoria: { id: 'cat-1', nome: 'Moradia' } }),
        vencimentoFalso({ nome: 'Avulsa', recorrenciaId: 'r-2' }),
        faturaInter,
      ],
    });
    renderComApp(<App />);

    expect((await linha('Aluguel')).querySelector('.bg-cat-moradia')).toBeInTheDocument();
    expect((await linha('Avulsa')).querySelector('.bg-cat-neutra')).toBeInTheDocument();
    expect((await linha('Fatura Inter')).querySelector('.bg-cat-cartao')).toBeInTheDocument();
  });

  it('cancelar não mostra aviso de sucesso', async () => {
    backendPainel({ vencimentos: [vencimentoFalso(), faturaInter] });
    renderComApp(<App />);

    for (const [nome, botao] of [
      ['Aluguel', 'Paguei'],
      ['Fatura Inter', 'Pagar fatura'],
    ]) {
      await userEvent.click(within(await linha(nome)).getByRole('button', { name: botao }));
      await userEvent.click(
        within(screen.getByRole('dialog')).getByRole('button', { name: 'Cancelar' }),
      );
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
      expect(screen.queryByText(/confirmado\./)).not.toBeInTheDocument();
    }
  });

  it('sem vencimentos, avisa', async () => {
    backendPainel({ vencimentos: [] });
    renderComApp(<App />);

    expect(
      await screen.findByText('Nada para pagar ou receber nos próximos 30 dias.'),
    ).toBeInTheDocument();
  });

  it('"Paguei" pela tabela cria o lançamento e recarrega o painel', async () => {
    const url = ROTAS_RECORRENCIAS.previsto('r-1', mes, 'confirmar');
    const { fetchMock, corpos } = backendQueEsvazia(
      [vencimentoFalso({ data: hoje, mesReferencia: mes })],
      url,
    );
    renderComApp(<App />);

    await userEvent.click(within(await linha('Aluguel')).getByRole('button', { name: 'Paguei' }));
    const dialogo = screen.getByRole('dialog', { name: 'Paguei: Aluguel' });
    await within(dialogo).findByRole('option', { name: 'Nubank' });
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Paguei' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(corpos[url]).toEqual({
      valor: '-1500.00',
      data: hoje,
      contaId: 'c-1',
      incluidoNoSaldoInicial: false,
    });
    expect(
      await screen.findByText('Nada para pagar ou receber nos próximos 30 dias.'),
    ).toBeInTheDocument();
    expect(buscas(fetchMock, ROTAS_PAINEL.saldos(mes))).toBe(2);
    expect(screen.getByText('Aluguel: pagamento confirmado.')).toBeInTheDocument();
  });

  it('"Confirmar na fatura" pela tabela cria a compra e recarrega o painel', async () => {
    const url = ROTAS_RECORRENCIAS.previsto('r-3', mes, 'confirmar');
    const netflix = vencimentoFalso({
      nome: 'Netflix',
      data: hoje,
      valor: '-55.90',
      conta: null,
      cartao: { id: 'k-1', nome: 'Inter' },
      recorrenciaId: 'r-3',
      mesReferencia: mes,
    });
    const { fetchMock, corpos } = backendQueEsvazia([netflix], url);
    renderComApp(<App />);

    await userEvent.click(
      within(await linha('Netflix')).getByRole('button', { name: 'Confirmar na fatura' }),
    );
    const dialogo = screen.getByRole('dialog', { name: 'Confirmar na fatura: Netflix' });
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Confirmar na fatura' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(corpos[url]).toEqual({ valor: '-55.90', data: hoje, cartaoId: 'k-1' });
    expect(
      await screen.findByText('Nada para pagar ou receber nos próximos 30 dias.'),
    ).toBeInTheDocument();
    expect(buscas(fetchMock, ROTAS_PAINEL.saldos(mes))).toBe(2);
    expect(screen.getByText('Netflix: compra confirmada na fatura.')).toBeInTheDocument();
  });

  it('"Pagar fatura" pela tabela paga o total e recarrega o painel', async () => {
    const url = ROTAS_CARTOES.pagar('k-1', mes);
    const { fetchMock, corpos } = backendQueEsvazia([faturaInter], url);
    renderComApp(<App />);

    await userEvent.click(
      within(await linha('Fatura Inter')).getByRole('button', { name: 'Pagar fatura' }),
    );
    const dialogo = screen.getByRole('dialog', { name: 'Pagar fatura: Inter' });
    await within(dialogo).findByRole('option', { name: 'Nubank' });
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Pagar fatura' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(corpos[url]).toEqual({
      data: hoje,
      contaId: 'c-1',
      total: '-350.00',
      incluidoNoSaldoInicial: false,
    });
    expect(
      await screen.findByText('Nada para pagar ou receber nos próximos 30 dias.'),
    ).toBeInTheDocument();
    expect(buscas(fetchMock, ROTAS_PAINEL.saldos(mes))).toBe(2);
    expect(screen.getByText('Fatura Inter: pagamento confirmado.')).toBeInTheDocument();
  });

  it('erro nos vencimentos não esconde os saldos', async () => {
    backendPainel({ vencimentos: () => erroJson(500, 'Falhou') });
    renderComApp(<App />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível carregar os vencimentos',
    );
    expect(await card('Saldo atual')).toHaveTextContent('R$ 1.000,00');
  });

  it('erro nos saldos não esconde os vencimentos', async () => {
    backendPainel({
      saldos: () => erroJson(500, 'Falhou'),
      vencimentos: [vencimentoFalso()],
    });
    renderComApp(<App />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível carregar os saldos',
    );
    expect(await linha('Aluguel')).toBeInTheDocument();
  });

  const produtos = (lista: Investimento[]) => () =>
    Response.json({ total: TOTAL, produtos: lista });

  it('só com investimentos, mostra os blocos, e não o convite', async () => {
    backendPainel({
      contas: [],
      extras: { [ROTAS_INVESTIMENTOS.investimentos]: produtos([produtoFalso()]) },
    });
    renderComApp(<App />);

    expect(await screen.findByRole('region', { name: 'Saldo atual' })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Criar a primeira conta' })).not.toBeInTheDocument();
  });

  it('com conta, não busca os produtos', async () => {
    const { fetchMock } = backendPainel();
    renderComApp(<App />);

    await screen.findByRole('region', { name: 'Saldo atual' });
    expect(buscas(fetchMock, ROTAS_INVESTIMENTOS.investimentos)).toBe(0);
  });

  it('sem nenhuma conta nem produto, só o convite para criar a primeira', async () => {
    const { fetchMock } = backendPainel({
      contas: [],
      extras: { [ROTAS_INVESTIMENTOS.investimentos]: produtos([]) },
    });
    renderComApp(<App />);

    expect(await screen.findByRole('link', { name: 'Criar a primeira conta' })).toHaveAttribute(
      'href',
      '/contas/nova',
    );
    expect(screen.queryByRole('region', { name: 'Saldo atual' })).not.toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Próximos vencimentos' })).not.toBeInTheDocument();
    expect(buscas(fetchMock, ROTAS_PAINEL.vencimentos)).toBe(0);
  });
});
