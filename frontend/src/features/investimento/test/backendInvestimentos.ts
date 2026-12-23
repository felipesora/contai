import { ROTAS_AUTH, ROTAS_CONTAS, ROTAS_INVESTIMENTOS } from '@/api/rotas';
import type { Conta } from '@/api/contas';
import type { Investimento, TotalInvestido } from '@/api/investimentos';
import type {
  InvestimentoDetalhado,
  ItemDoHistorico,
} from '@/features/investimento/api/investimentos';
import { backendFalso } from '@/test/backendFalso';
import { usuarioFalso } from '@/test/usuarios';

type Rota = Parameters<typeof backendFalso>[0][string];

export function produtoFalso(dados: Partial<Investimento> = {}): Investimento {
  return {
    id: 'p-1',
    nome: 'CDB 2028',
    tipo: 'CDB',
    instituicao: 'Nubank',
    valorAtual: '2096.10',
    aplicado: '2000.00',
    resgatado: '0.00',
    rendimento: '96.10',
    rendimentoPercentual: '4.8',
    atualizadoEm: '2026-12-20',
    aplicadoInicial: '2000.00',
    dataReferencia: '2026-12-01',
    arquivado: false,
    ...dados,
  };
}

/** Criado e nunca atualizado: ainda não se sabe o rendimento. */
export const nuncaAtualizado = (dados: Partial<Investimento> = {}) =>
  produtoFalso({
    valorAtual: '2000.00',
    rendimento: null,
    rendimentoPercentual: null,
    atualizadoEm: null,
    ...dados,
  });

export const TOTAL: TotalInvestido = {
  valorAtual: '2096.10',
  aplicado: '2000.00',
  resgatado: '0.00',
  rendimento: '96.10',
  rendimentoPercentual: '4.8',
};

type Opcoes = {
  produtos?: Investimento[];
  arquivados?: Investimento[];
  total?: Partial<TotalInvestido>;
  contas?: Conta[];
  /** A resposta do POST; por padrão, 201 com o produto criado, que passa a existir no detalhe. */
  aoCriar?: () => Response;
  criado?: Investimento;
  extras?: Record<string, Rota>;
};

/** O /me de um usuário aprovado, as contas, as duas listas e o detalhe de cada produto. `enviado` é o corpo do POST. */
export function backendInvestimentos({
  produtos = [],
  arquivados = [],
  total = {},
  contas = [],
  criado = nuncaAtualizado({ id: 'p-9' }),
  aoCriar,
  extras = {},
}: Opcoes = {}) {
  const envios: unknown[] = [];
  const detalhe = (produto: Investimento): InvestimentoDetalhado => ({ ...produto, historico: [] });
  const lista = (itens: Investimento[]) => () =>
    Response.json({ total: { ...TOTAL, ...total }, produtos: itens });
  const fetchMock = backendFalso({
    [ROTAS_AUTH.me]: () => Response.json(usuarioFalso()),
    [ROTAS_CONTAS.contas]: () => Response.json(contas),
    [ROTAS_INVESTIMENTOS.arquivados]: lista(arquivados),
    [ROTAS_INVESTIMENTOS.investimentos]: (init) => {
      if (init?.method !== 'POST') return lista(produtos)();
      envios.push(JSON.parse(String(init.body)));
      return aoCriar?.() ?? Response.json(detalhe(criado), { status: 201 });
    },
    ...Object.fromEntries(
      [...produtos, ...arquivados, criado].map((produto) => [
        ROTAS_INVESTIMENTOS.investimento(produto.id),
        () => Response.json(detalhe(produto)),
      ]),
    ),
    ...extras,
  });
  return { fetchMock, envios };
}

export function itemFalso(dados: Partial<ItemDoHistorico> = {}): ItemDoHistorico {
  return {
    tipo: 'VALOR',
    id: 'v-1',
    transferenciaId: null,
    data: '2026-12-20',
    valor: '2096.10',
    variacao: '96.10',
    descricao: null,
    incluidoNoSaldoDaConta: null,
    conta: null,
    ...dados,
  };
}

/** Aplicação de 500,00 que saiu de Nubank (c-1). */
export const aplicacaoFalsa = (dados: Partial<ItemDoHistorico> = {}) =>
  itemFalso({
    tipo: 'APLICACAO',
    id: 'l-1',
    transferenciaId: 't-1',
    data: '2026-12-10',
    valor: '500.00',
    variacao: null,
    incluidoNoSaldoDaConta: false,
    conta: { id: 'c-1', nome: 'Nubank', arquivada: false },
    ...dados,
  });

type Escrita = { metodo: string; rota: string; corpo: unknown };

/**
 * Um produto p-1 na tela de detalhe. Uma escrita aceita troca o produto pelo `depois`, para o teste ver a tela
 * recarregar; `recusa` faz toda escrita falhar com ela.
 */
export function backendDoProduto({
  produto,
  depois,
  recusa,
  contas = [],
}: {
  produto: InvestimentoDetalhado;
  depois?: InvestimentoDetalhado;
  recusa?: () => Response;
  contas?: Conta[];
}) {
  const escritas: Escrita[] = [];
  let atual = produto;
  const { fetchMock } = backendInvestimentos({ contas });
  const semProduto = fetchMock.getMockImplementation()!;
  fetchMock.mockImplementation(async (url, init) => {
    const rota = String(url);
    const metodo = init?.method ?? 'GET';
    if (metodo === 'GET') {
      return rota === ROTAS_INVESTIMENTOS.investimento(produto.id)
        ? Response.json(atual)
        : semProduto(url, init);
    }
    escritas.push({ metodo, rota, corpo: init?.body ? JSON.parse(String(init.body)) : undefined });
    if (recusa) return recusa();
    atual = depois ?? atual;
    return metodo === 'DELETE' ? new Response(null, { status: 204 }) : Response.json(atual);
  });
  return { escritas, fetchMock };
}
