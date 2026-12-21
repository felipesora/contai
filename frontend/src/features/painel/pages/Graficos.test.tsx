import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import type { GastoDaCategoria, MesDoAno } from '@/features/painel/api/painel';
import { backendPainel, gastoFalso, mesesFalsos } from '@/features/painel/test/backendPainel';
import { formatarMes, mesAtual, somarMeses, type Mes } from '@/lib/mes';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const mes = mesAtual();
const ano = Number(mes.slice(0, 4));

const grafico = (titulo: string | RegExp) => screen.findByRole('region', { name: titulo });
const tabela = async (titulo: string | RegExp, legenda: string | RegExp) =>
  within(await grafico(titulo)).findByRole('table', { name: legenda });
const linhasDaTabela = (t: HTMLElement) =>
  within(t)
    .getAllByRole('row')
    .map((tr) =>
      within(tr)
        .queryAllByRole('cell')
        .map((c) => c.textContent!.replace(/\s/g, ' ')),
    )
    .filter((celulas) => celulas.length > 0);

function comMeses(dados: Partial<Record<Mes, Partial<MesDoAno>>>) {
  return { meses: (a: number) => Response.json(mesesFalsos(a, dados)) };
}

function comGastos(gastos: GastoDaCategoria[]) {
  return { gastos: () => Response.json(gastos) };
}

describe('Gráfico do mês', () => {
  it('as três barras com os valores da API', async () => {
    backendPainel(
      comMeses({ [mes]: { receitas: '4100.50', despesas: '3000.00', investimentos: '250.00' } }),
    );
    renderComApp(<App />);

    const t = await tabela('O mês', /Receitas, despesas e investimentos de/);
    expect(linhasDaTabela(t)).toEqual([['R$ 4.100,50'], ['R$ 3.000,00'], ['R$ 250,00']]);
    expect(
      within(await grafico('O mês')).getByText(
        'Só o que entrou, saiu e foi investido neste mês, até hoje',
      ),
    ).toBeInTheDocument();
  });

  it('mês sem nada mostra o estado vazio', async () => {
    backendPainel();
    renderComApp(<App />);
    expect(
      await within(await grafico('O mês')).findByText(
        `Nenhuma receita, despesa ou investimento em ${formatarMes(mes)}.`,
      ),
    ).toBeInTheDocument();
  });

  it('mês futuro ainda não começou', async () => {
    backendPainel();
    renderComApp(<App />);
    await grafico('O mês');
    await userEvent.click(screen.getByRole('button', { name: 'Próximo mês' }));
    expect(
      await within(await grafico('O mês')).findByText('Este mês ainda não começou.'),
    ).toBeInTheDocument();
  });

  it('carregando e erro, sem esconder o resto', async () => {
    backendPainel({ meses: () => erroJson(500, 'Falhou') });
    renderComApp(<App />);
    expect(within(await grafico('O mês')).getByRole('status')).toHaveTextContent(
      'Carregando o mês…',
    );
    expect(
      await within(await grafico('O mês')).findByText(/Não foi possível carregar o mês/),
    ).toBeInTheDocument();
    expect(
      await within(await grafico(`O ano de ${ano}`)).findByText(/Não foi possível carregar o ano/),
    ).toBeInTheDocument();
    expect(await screen.findByRole('region', { name: 'Saldo atual' })).toBeInTheDocument();
  });
});

describe('Gastos por categoria', () => {
  const categoria = () => grafico('Gastos por categoria');
  const itens = async () =>
    within(
      await within(await categoria()).findByRole('list', { name: 'Gastos por categoria' }),
    ).getAllByRole('listitem');

  it('pago e previsto, com o total, da maior para a menor e "Sem categoria" pela soma', async () => {
    backendPainel(
      comGastos([
        gastoFalso('Lazer', '100.00'),
        gastoFalso('Mercado', '600.00', '300.00'),
        gastoFalso(null, '450.00'),
      ]),
    );
    renderComApp(<App />);

    const [mercado, sem, lazer] = await itens();
    expect(within(mercado).getByRole('link')).toHaveTextContent('Mercado');
    expect(mercado).toHaveTextContent('Pago R$ 600,00, previsto R$ 300,00, total R$ 900,00');
    expect(sem).toHaveTextContent('Sem categoria');
    expect(lazer).toHaveTextContent('R$ 100,00');
    expect(
      within(await categoria()).getByText('O que já foi pago e o que ainda está previsto no mês'),
    ).toBeInTheDocument();
  });

  it('negativa mostra o número', async () => {
    backendPainel(comGastos([gastoFalso('Mercado', '50.00'), gastoFalso('Estorno', '-80.00')]));
    renderComApp(<App />);
    const [, estorno] = await itens();
    expect(estorno).toHaveTextContent('-R$ 80,00');
  });

  it('as 8 maiores, e "Ver todas" mostra o resto', async () => {
    backendPainel(
      comGastos(Array.from({ length: 10 }, (_, i) => gastoFalso(`C${i}`, `${100 - i}.00`))),
    );
    renderComApp(<App />);

    expect(await itens()).toHaveLength(8);
    await userEvent.click(screen.getByRole('button', { name: 'Ver todas (mais 2)' }));
    expect(await itens()).toHaveLength(10);
    await userEvent.click(screen.getByRole('button', { name: 'Ver só as 8 maiores' }));
    expect(await itens()).toHaveLength(8);
  });

  it('o nome leva para Lançamentos, com o mês e a categoria', async () => {
    const anterior = somarMeses(mes, -1);
    backendPainel({
      gastos: (m: Mes) =>
        Response.json(
          m === anterior
            ? [gastoFalso('Mercado', '10.00', '0.00', 'cat-m'), gastoFalso(null, '5.00')]
            : [],
        ),
    });
    renderComApp(<App />);
    await categoria();
    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));

    const [mercado, sem] = await itens();
    expect(within(mercado).getByRole('link', { name: 'Mercado' })).toHaveAttribute(
      'href',
      `/lancamentos?mes=${anterior}&tipo=DESPESA&categoria=cat-m`,
    );
    expect(within(sem).getByRole('link', { name: 'Sem categoria' })).toHaveAttribute(
      'href',
      `/lancamentos?mes=${anterior}&tipo=DESPESA&categoria=sem`,
    );
  });

  it('sem gastos, avisa', async () => {
    backendPainel();
    renderComApp(<App />);
    expect(
      await within(await categoria()).findByText(
        `Nenhum gasto pago ou previsto em ${formatarMes(mes)}.`,
      ),
    ).toBeInTheDocument();
  });

  it('carregando e erro', async () => {
    backendPainel({ gastos: () => erroJson(422, 'Escolha um mês até 24 meses à frente.') });
    renderComApp(<App />);
    expect(within(await categoria()).getByRole('status')).toHaveTextContent(
      'Carregando gastos por categoria…',
    );
    expect(
      await within(await categoria()).findByText(/Escolha um mês até 24 meses à frente/),
    ).toBeInTheDocument();
  });
});

describe('Gráfico do ano', () => {
  const doAno = () => grafico(`O ano de ${ano}`);
  /** O quadro com os valores do mês ativo, como "janeiro de 2026 · Receitas R$ 1.000,00 · …". */
  const quadro = async () => {
    const regiao = await doAno();
    const q = await waitFor(() => {
      const achado = regiao.querySelector<HTMLElement>('[aria-live="polite"]');
      if (!achado) throw new Error('O quadro ainda não apareceu');
      return achado;
    });
    return [q.querySelector('p')!, ...q.querySelectorAll('dl > div, p + p')]
      .map((parte) => [...parte.childNodes].map((n) => n.textContent).join(' '))
      .join(' · ')
      .replace(/\s+/g, ' ')
      .trim();
  };
  const botoes = async () =>
    within(await within(await doAno()).findByRole('group', { name: 'Meses do ano' })).getAllByRole(
      'button',
    );

  /** Dado nos meses do ano até o atual; `quantos` limita aos primeiros. */
  function anoComDado(quantos = 12) {
    const dados: Partial<Record<Mes, Partial<MesDoAno>>> = {};
    for (let i = 1; i <= quantos; i++) {
      const m = `${ano}-${String(i).padStart(2, '0')}` as Mes;
      if (m > mes) break;
      dados[m] = { receitas: `${i}000.00`, despesas: '500.00', investimentos: '100.00' };
    }
    return comMeses(dados);
  }

  it('a tabela tem os meses até o último com dado; os futuros ficam de fora', async () => {
    backendPainel(anoComDado());
    renderComApp(<App />);

    const t = await tabela(
      `O ano de ${ano}`,
      `Receitas, despesas e investimentos de cada mês de ${ano}`,
    );
    const mesesComDado = Number(mes.slice(5));
    expect(linhasDaTabela(t)).toHaveLength(mesesComDado);
    expect(linhasDaTabela(t)[0]).toEqual(['R$ 1.000,00', 'R$ 500,00', 'R$ 100,00']);
  });

  it('com um mês só de dado, desenha os marcadores', async () => {
    // Como em janeiro, o primeiro mês de uso: o resto do ano ainda é nulo
    const meses = mesesFalsos(ano).map((item, i) =>
      i === 0
        ? { ...item, receitas: '1000.00', despesas: '500.00', investimentos: '100.00' }
        : { ...item, receitas: null, despesas: null, investimentos: null },
    );
    backendPainel({ meses: () => Response.json(meses) });
    renderComApp(<App />);
    await quadro();
    // Um marcador por série, no único mês
    const marcadores = (await doAno()).querySelectorAll('.bg-receitas.absolute');
    expect(marcadores).toHaveLength(1);
  });

  it('começa no mês do topo e mostra os três valores dele', async () => {
    backendPainel(anoComDado());
    renderComApp(<App />);
    const numero = Number(mes.slice(5)).toLocaleString('pt-BR');
    expect(await quadro()).toBe(
      `${formatarMes(mes)} · Receitas R$ ${numero}.000,00 · Despesas R$ 500,00 · Investimentos R$ 100,00`.replace(
        /\s+/g,
        ' ',
      ),
    );
  });

  it('pelo teclado, as setas trocam o mês e mostram os valores', async () => {
    backendPainel(anoComDado());
    renderComApp(<App />);
    const lista = await botoes();
    const atual = Number(mes.slice(5)) - 1;
    expect(lista[atual]).toHaveAttribute('tabindex', '0');

    lista[atual].focus();
    await userEvent.keyboard('{Home}');
    expect(lista[0]).toHaveFocus();
    expect(await quadro()).toEqual(
      expect.stringContaining(`${formatarMes(`${ano}-01`)} · Receitas R$ 1.000,00`),
    );

    await userEvent.keyboard('{End}');
    expect(lista[11]).toHaveFocus();
    const dezembro = `${ano}-12` as Mes;
    expect(await quadro()).toEqual(
      expect.stringContaining(
        dezembro > mes ? 'Este mês ainda não começou.' : 'Receitas R$ 12.000,00',
      ),
    );
  });

  it('o mouse num mês mostra os valores dele', async () => {
    backendPainel(anoComDado());
    renderComApp(<App />);
    const lista = await botoes();
    await userEvent.hover(lista[0]);
    expect(await quadro()).toEqual(expect.stringContaining('Receitas R$ 1.000,00'));
  });

  it('ano sem nada mostra o estado vazio', async () => {
    backendPainel();
    renderComApp(<App />);
    expect(
      await within(await doAno()).findByText(
        `Nenhuma receita, despesa ou investimento em ${ano} até agora.`,
      ),
    ).toBeInTheDocument();
  });

  it('segue o ano do mês do topo', async () => {
    const { fetchMock } = backendPainel();
    renderComApp(<App />);
    await doAno();
    for (let i = 0; i < 12; i++) {
      await userEvent.click(screen.getByRole('button', { name: 'Próximo mês' }));
    }
    expect(await grafico(`O ano de ${ano + 1}`)).toBeInTheDocument();
    await waitFor(() =>
      expect(fetchMock.mock.calls.some(([url]) => String(url).endsWith(`ano=${ano + 1}`))).toBe(
        true,
      ),
    );
  });
});
