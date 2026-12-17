import type { Categoria, TotalDoMes } from '@/api/categorias';
import { ROTAS_AUTH, ROTAS_CATEGORIAS } from '@/api/rotas';
import { backendFalso } from '@/test/backendFalso';
import { usuarioFalso } from '@/test/usuarios';

type Rota = Parameters<typeof backendFalso>[0][string];

export function categoriaFalsa(dados: Partial<Categoria> = {}): Categoria {
  return { id: 'cat-1', nome: 'Mercado', tipo: 'DESPESA', arquivada: false, ...dados };
}

export function totalFalso(dados: Partial<TotalDoMes> = {}): TotalDoMes {
  return { categoria: null, tipo: 'DESPESA', total: '0.00', ...dados };
}

/**
 * Backend falso das telas de categoria: o /me de um usuário aprovado, as ativas, as arquivadas e os
 * totais de cada mês (por mês "AAAA-MM"; mês sem entrada responde lista vazia). `extras` acrescenta ou
 * troca rotas; `corpos` guarda o JSON enviado em cada escrita, por URL.
 */
export function backendCategorias({
  ativas = [] as Categoria[],
  arquivadas = [] as Categoria[],
  totais = {} as Record<string, TotalDoMes[]>,
  extras = {} as Record<string, Rota>,
} = {}) {
  const corpos: Record<string, unknown> = {};
  const rotas: Record<string, Rota> = {
    [ROTAS_AUTH.me]: () => Response.json(usuarioFalso()),
    [ROTAS_CATEGORIAS.categorias]: () => Response.json(ativas),
    [ROTAS_CATEGORIAS.arquivadas]: () => Response.json(arquivadas),
  };
  for (const [url, rota] of Object.entries(extras)) {
    rotas[url] = (init) => {
      if (init?.body) corpos[url] = JSON.parse(String(init.body));
      return rota(init);
    };
  }

  const fetchMock = backendFalso(rotas);
  // Totais de qualquer mês: o teste não precisa listar as URLs de cada um.
  const padrao = fetchMock.getMockImplementation()!;
  fetchMock.mockImplementation(async (url, init) => {
    const texto = String(url);
    const mes = /\/api\/categorias\/totais\?mes=(\d{4}-\d{2})$/.exec(texto)?.[1];
    if (mes && !rotas[texto]) return Response.json(totais[mes] ?? []);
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
