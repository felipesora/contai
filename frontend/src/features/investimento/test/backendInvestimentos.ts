import { ROTAS_AUTH, ROTAS_CONTAS, ROTAS_INVESTIMENTOS } from '@/api/rotas';
import type { Conta } from '@/api/contas';
import type {
  Investimento,
  InvestimentoDetalhado,
  TotalInvestido,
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

const TOTAL: TotalInvestido = {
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
