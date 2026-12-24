import { act, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_INVESTIMENTOS } from '@/api/rotas';
import {
  backendInvestimentos,
  nuncaAtualizado,
  produtoFalso,
} from '@/features/investimento/test/backendInvestimentos';
import { hojeEmSaoPaulo } from '@/lib/datas';
import { ocultarValores } from '@/lib/valoresOcultos';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => {
  vi.restoreAllMocks();
  act(() => ocultarValores(false));
});

const diasAtras = (dias: number) =>
  new Date(Date.parse(hojeEmSaoPaulo()) - dias * 86_400_000).toISOString().slice(0, 10);

const abrir = (rota = '/investimentos') => renderComApp(<App />, { rota });
const card = (nome: string) => screen.findByRole('link', { name: new RegExp(nome) });
const total = async () => within(await screen.findByRole('region', { name: 'Total investido' }));

describe('Investimentos', () => {
  it('mostra os números de um produto atualizado e leva ao detalhe', async () => {
    backendInvestimentos({
      produtos: [produtoFalso({ atualizadoEm: diasAtras(3), resgatado: '50.00' })],
    });
    abrir();

    const cdb = await card('CDB 2028');
    expect(cdb).toHaveAttribute('href', '/investimentos/p-1');
    expect(cdb).toHaveTextContent('CDB · Nubank');
    expect(cdb).toHaveTextContent('R$ 2.096,10');
    expect(cdb).toHaveTextContent(', há 3 dias');
    expect(cdb).toHaveTextContent('AplicadoR$ 2.000,00');
    expect(cdb).toHaveTextContent('ResgatadoR$ 50,00');
    expect(cdb).toHaveTextContent('Rendimento+R$ 96,10 (4,8%)');
    expect(within(cdb).getByText('+R$ 96,10').parentElement).toHaveClass('text-sucesso');
    expect(cdb).not.toHaveTextContent('Desatualizado');
  });

  it('marca como desatualizado depois de 30 dias', async () => {
    backendInvestimentos({
      produtos: [
        produtoFalso({ id: 'p-1', nome: 'Trinta', atualizadoEm: diasAtras(30) }),
        produtoFalso({ id: 'p-2', nome: 'Trinta e um', atualizadoEm: diasAtras(31) }),
      ],
    });
    abrir();

    expect(await card('Trinta CDB')).not.toHaveTextContent('Desatualizado');
    expect(await card('Trinta e um')).toHaveTextContent('Desatualizado');
  });

  it('nunca atualizado convida a atualizar, em vez de mostrar rendimento zero', async () => {
    backendInvestimentos({
      produtos: [nuncaAtualizado()],
      total: { valorAtual: '2000.00', rendimento: null, rendimentoPercentual: null },
    });
    abrir();

    const cdb = await card('CDB 2028');
    expect(cdb).toHaveTextContent('Valor ainda não atualizado');
    expect(cdb).toHaveTextContent('RendimentoAtualize para ver');
    expect(cdb).not.toHaveTextContent('Resgatado');
    expect((await total()).getByText('Atualize um produto para ver')).toBeInTheDocument();
  });

  it('a perda fica em vermelho e com o sinal; o rendimento zero, sem cor nem sinal', async () => {
    backendInvestimentos({
      produtos: [
        produtoFalso({ nome: 'Ações', rendimento: '-53.50', rendimentoPercentual: '-5.4' }),
        produtoFalso({
          id: 'p-2',
          nome: 'Parado',
          rendimento: '0.00',
          rendimentoPercentual: '0.0',
        }),
      ],
    });
    abrir();

    const acoes = await card('Ações');
    expect(acoes).toHaveTextContent('-R$ 53,50 (-5,4%)');
    expect(within(acoes).getByText('-R$ 53,50').parentElement).toHaveClass('text-erro');
    const zero = within(await card('Parado')).getByText('R$ 0,00').parentElement;
    expect(zero).not.toHaveClass('text-sucesso');
    expect(zero).not.toHaveClass('text-erro');
  });

  it('o zerado há muito tempo não fica desatualizado', async () => {
    backendInvestimentos({
      produtos: [produtoFalso({ valorAtual: '0.00', atualizadoEm: diasAtras(90) })],
    });
    abrir();
    expect(await card('CDB 2028')).not.toHaveTextContent('Desatualizado');
  });

  it('soma tudo no bloco do topo, e o resgatado só aparece se houver', async () => {
    backendInvestimentos({ produtos: [produtoFalso()] });
    const { unmount } = abrir();
    let bloco = await total();
    expect(bloco.getByText('R$ 2.096,10')).toBeInTheDocument();
    expect(bloco.getByText('R$ 2.000,00')).toBeInTheDocument();
    expect(bloco.getByText('(4,8%)')).toBeInTheDocument();
    expect(bloco.queryByText('Resgatado')).not.toBeInTheDocument();
    unmount();

    vi.restoreAllMocks();
    backendInvestimentos({ produtos: [produtoFalso()], total: { resgatado: '800.00' } });
    abrir();
    bloco = await total();
    expect(bloco.getByText('Resgatado')).toBeInTheDocument();
    expect(bloco.getByText('R$ 800,00')).toBeInTheDocument();
  });

  it('com os valores ocultos, ganho e perda ficam iguais: sem sinal, cor nem percentual', async () => {
    backendInvestimentos({
      produtos: [
        produtoFalso({ nome: 'Ganhou' }),
        produtoFalso({
          id: 'p-2',
          nome: 'Perdeu',
          rendimento: '-53.50',
          rendimentoPercentual: '-5.4',
        }),
      ],
    });
    abrir();
    await userEvent.click(await screen.findByRole('button', { name: 'Ocultar valores' }));

    const rendimento = async (nome: string) =>
      within(await card(nome)).getByText('Rendimento').nextElementSibling!.innerHTML;
    expect(await rendimento('Ganhou')).toBe(await rendimento('Perdeu'));
    expect(await rendimento('Perdeu')).toContain('R$ ••••');
    expect(document.querySelector('main')!.innerHTML).not.toMatch(/%\)|text-sucesso|text-erro/);
  });

  it('não mostra o seletor de mês', async () => {
    backendInvestimentos({ produtos: [produtoFalso()] });
    abrir();
    await card('CDB 2028');
    expect(screen.queryByRole('button', { name: /mês/i })).not.toBeInTheDocument();
  });

  it('sem produtos, convida a cadastrar o primeiro', async () => {
    backendInvestimentos();
    abrir();
    expect(await screen.findByText('Você ainda não tem produtos.')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Cadastrar o primeiro produto' })).toHaveAttribute(
      'href',
      '/investimentos/novo',
    );
    expect(screen.queryByRole('region', { name: 'Total investido' })).not.toBeInTheDocument();
  });

  it('com erro, tenta de novo', async () => {
    let falhar = true;
    backendInvestimentos({
      extras: {
        [ROTAS_INVESTIMENTOS.investimentos]: () =>
          falhar
            ? erroJson(500, 'Erro interno')
            : Response.json({
                total: {
                  valorAtual: '0.00',
                  aplicado: '0.00',
                  resgatado: '0.00',
                  rendimento: null,
                  rendimentoPercentual: null,
                },
                produtos: [],
              }),
      },
    });
    abrir();
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível carregar os investimentos',
    );
    falhar = false;
    await userEvent.click(screen.getByRole('button', { name: 'Tentar de novo' }));
    expect(await screen.findByText('Você ainda não tem produtos.')).toBeInTheDocument();
  });
});

describe('Produtos arquivados', () => {
  it('lista só para consulta, sem pedir atualização', async () => {
    backendInvestimentos({
      arquivados: [
        nuncaAtualizado({ arquivado: true }),
        produtoFalso({ id: 'p-2', nome: 'Velho', atualizadoEm: diasAtras(90), arquivado: true }),
      ],
    });
    abrir('/investimentos/arquivados');
    expect(await card('CDB 2028')).toHaveTextContent('RendimentoSem valor informado');
    expect(await card('Velho')).not.toHaveTextContent('Desatualizado');
  });

  it('vazio e erro', async () => {
    backendInvestimentos();
    const { unmount } = abrir('/investimentos/arquivados');
    expect(await screen.findByText('Você não tem produtos arquivados.')).toBeInTheDocument();
    unmount();

    vi.restoreAllMocks();
    backendInvestimentos({
      extras: { [ROTAS_INVESTIMENTOS.arquivados]: () => erroJson(500, 'Erro interno') },
    });
    abrir('/investimentos/arquivados');
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível carregar os produtos arquivados',
    );
  });
});

describe('Detalhe do produto', () => {
  it('mostra o cabeçalho e os números', async () => {
    backendInvestimentos({ produtos: [produtoFalso()] });
    abrir('/investimentos/p-1');
    expect(await screen.findByRole('heading', { name: 'CDB 2028' })).toBeInTheDocument();
    expect(screen.getByText('+R$ 96,10')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: '← Voltar' })).toHaveAttribute(
      'href',
      '/investimentos',
    );
  });

  it('aceita o histórico com todos os tipos que a API manda', async () => {
    const item = (tipo: string) => ({
      tipo,
      id: tipo,
      transferenciaId: tipo === 'APLICACAO' || tipo === 'RESGATE' ? 't-1' : null,
      data: '2026-12-20',
      valor: '10.00',
      variacao: tipo === 'VALOR' ? '-1.50' : null,
      descricao: null,
      incluidoNoSaldoDaConta: tipo === 'APLICACAO' || tipo === 'RESGATE' ? false : null,
      conta:
        tipo === 'APLICACAO' || tipo === 'RESGATE'
          ? { id: 'c-1', nome: 'Nubank', arquivada: false }
          : null,
    });
    backendInvestimentos({
      extras: {
        [ROTAS_INVESTIMENTOS.investimento('p-1')]: () =>
          Response.json({
            ...produtoFalso(),
            historico: ['VALOR', 'APLICACAO', 'RESGATE', 'RECEITA', 'DESPESA'].map(item),
          }),
      },
    });
    abrir('/investimentos/p-1');
    expect(await screen.findByRole('heading', { name: 'CDB 2028' })).toBeInTheDocument();
  });

  it('abre o arquivado e volta para os arquivados', async () => {
    backendInvestimentos({ arquivados: [produtoFalso({ arquivado: true })] });
    abrir('/investimentos/p-1');
    expect(await screen.findByText(/Produto arquivado: só para consulta/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: '← Voltar' })).toHaveAttribute(
      'href',
      '/investimentos/arquivados',
    );
  });

  it('produto que não existe leva de volta à lista; outro erro deixa tentar de novo', async () => {
    backendInvestimentos({
      extras: {
        [ROTAS_INVESTIMENTOS.investimento('nao-ha')]: () =>
          erroJson(404, 'Investimento não encontrado.'),
        [ROTAS_INVESTIMENTOS.investimento('falha')]: () => erroJson(500, 'Erro interno'),
      },
    });
    const { unmount } = abrir('/investimentos/nao-ha');
    expect(await screen.findByText(/Produto não encontrado/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Ver meus investimentos' })).toBeInTheDocument();
    unmount();

    abrir('/investimentos/falha');
    expect(await screen.findByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });
});
