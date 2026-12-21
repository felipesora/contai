import type { Categoria } from '@/api/categorias';
import type { Conta } from '@/api/contas';
import { ROTAS_AUTH, ROTAS_CATEGORIAS, ROTAS_CONTAS, ROTAS_RECORRENCIAS } from '@/api/rotas';
import type { Previsto, Previstos } from '@/features/recorrencia/api/previstos';
import type { Recorrencia } from '@/features/recorrencia/api/recorrencias';
import { backendFalso } from '@/test/backendFalso';
import { usuarioFalso } from '@/test/usuarios';

type Rota = Parameters<typeof backendFalso>[0][string];

export function contaFalsa(dados: Partial<Conta> = {}): Conta {
  return {
    id: 'c-1',
    nome: 'Nubank',
    tipo: 'CORRENTE',
    instituicao: 'Nubank',
    produto: null,
    saldoInformado: '0.00',
    dataReferencia: '2026-12-01',
    arquivada: false,
    saldoAtual: '0.00',
    ...dados,
  };
}

export function categoriaFalsa(dados: Partial<Categoria> = {}): Categoria {
  return { id: 'cat-1', nome: 'Moradia', tipo: 'DESPESA', arquivada: false, ...dados };
}

/** Por padrão, o aluguel: despesa mensal, todo dia 10, na conta Nubank e sem categoria. */
export function recorrenciaFalsa(dados: Partial<Recorrencia> = {}): Recorrencia {
  return {
    id: 'r-1',
    nome: 'Aluguel',
    tipo: 'DESPESA',
    valor: '-1500.00',
    frequencia: 'MENSAL',
    mesDoAno: null,
    regra: { tipo: 'DIA_FIXO', numero: 10 },
    conta: { id: 'c-1', nome: 'Nubank', arquivada: false },
    cartao: null,
    categoria: null,
    inicio: '2026-12',
    fim: null,
    encerrada: false,
    ...dados,
  };
}

/** Por padrão, o aluguel de janeiro de 2027, ainda previsto, na conta Nubank. */
export function previstoFalso(dados: Partial<Previsto> = {}): Previsto {
  return {
    recorrenciaId: 'r-1',
    mesReferencia: '2027-01',
    nome: 'Aluguel',
    tipo: 'DESPESA',
    situacao: 'PREVISTO',
    data: '2027-01-11',
    dataAjustada: false,
    valor: '-1500.00',
    conta: { id: 'c-1', nome: 'Nubank', arquivada: false },
    cartao: null,
    categoria: null,
    lancamentoId: null,
    compraId: null,
    ...dados,
  };
}

/**
 * Backend falso das telas de recorrência: o /me de um usuário aprovado, as contas e categorias ativas
 * (opções do formulário), as recorrências ativas e as encerradas. `extras` acrescenta ou troca rotas;
 * `corpos` guarda o JSON enviado em cada escrita, por URL.
 */
export function backendRecorrencias({
  contas = [] as Conta[],
  categorias = [] as Categoria[],
  ativas = [] as Recorrencia[],
  encerradas = [] as Recorrencia[],
  previstos = {} as Record<string, Previstos>,
  extras = {} as Record<string, Rota>,
} = {}) {
  const corpos: Record<string, unknown> = {};
  const rotas: Record<string, Rota> = {
    [ROTAS_AUTH.me]: () => Response.json(usuarioFalso()),
    [ROTAS_CONTAS.contas]: () => Response.json(contas),
    [ROTAS_CATEGORIAS.categorias]: () => Response.json(categorias),
    [ROTAS_RECORRENCIAS.recorrencias]: () => Response.json(ativas),
    [ROTAS_RECORRENCIAS.encerradas]: () => Response.json(encerradas),
  };
  for (const [url, rota] of Object.entries(extras)) {
    rotas[url] = (init) => {
      if (init?.body) corpos[url] = JSON.parse(String(init.body));
      return rota(init);
    };
  }
  const fetchMock = backendFalso(rotas);
  // Previstos de qualquer mês: sem entrada, a lista vem vazia, e o teste não precisa listar as URLs
  const padrao = fetchMock.getMockImplementation()!;
  fetchMock.mockImplementation(async (url, init) => {
    const texto = String(url);
    const mes = /\/api\/recorrencias\/previstos\?mes=(\d{4}-\d{2})$/.exec(texto)?.[1];
    if (mes && !rotas[texto]) return Response.json(previstos[mes] ?? { atrasados: [], doMes: [] });
    return padrao(url, init);
  });
  return { fetchMock, corpos };
}

/** Rota que responde de um jeito no GET e de outro nas escritas (mesma URL, método diferente). */
export function porMetodo(rotas: { GET?: Rota; POST?: Rota; PUT?: Rota; DELETE?: Rota }): Rota {
  return (init) => {
    const metodo = (init?.method ?? 'GET') as keyof typeof rotas;
    const rota = rotas[metodo];
    return rota ? rota(init) : new Response(null, { status: 405 });
  };
}

/** Métodos e URLs de todas as chamadas feitas, para conferir o que a tela pediu. */
export function chamadas(fetchMock: ReturnType<typeof backendFalso>) {
  return fetchMock.mock.calls.map(([url, init]) => `${init?.method ?? 'GET'} ${String(url)}`);
}
