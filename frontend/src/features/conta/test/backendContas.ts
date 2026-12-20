import type { Categoria } from '@/api/categorias';
import {
  ROTAS_AUTH,
  ROTAS_CARTOES,
  ROTAS_CATEGORIAS,
  ROTAS_CONTAS,
  ROTAS_LANCAMENTOS,
} from '@/api/rotas';
import type { Conta } from '@/api/contas';
import type { CompraPaga } from '@/features/conta/api/comprasPagas';
import type { Lancamento, LancamentoDoMes } from '@/features/conta/api/contas';
import { backendFalso } from '@/test/backendFalso';
import { usuarioFalso } from '@/test/usuarios';

type Rota = Parameters<typeof backendFalso>[0][string];

/**
 * Backend falso das telas de conta: o /me de um usuário aprovado, a lista de contas ativas, a de
 * arquivadas, as categorias ativas (opções do formulário de lançamento), o extrato de cada conta no mês e
 * os lançamentos do mês de todas as contas (`doMes`, por mês), com as mesmas `comprasPagas` em cada um. `extras` acrescenta ou troca rotas (POST, PUT, erros). `corpos` guarda o JSON
 * enviado em cada escrita, por URL, para o teste conferir o que a tela mandou.
 */
export function backendContas({
  contas = [] as Conta[],
  arquivadas = [] as Conta[],
  categorias = [] as Categoria[],
  extratos = {} as Record<string, Lancamento[]>,
  doMes = {} as Record<string, LancamentoDoMes[]>,
  comprasPagas = [] as CompraPaga[],
  extras = {} as Record<string, Rota>,
} = {}) {
  const corpos: Record<string, unknown> = {};
  const registrar =
    (url: string, rota: Rota): Rota =>
    (init) => {
      if (init?.body) corpos[url] = JSON.parse(String(init.body));
      return rota(init);
    };

  const rotas: Record<string, Rota> = {
    [ROTAS_AUTH.me]: () => Response.json(usuarioFalso()),
    [ROTAS_CONTAS.contas]: () => Response.json(contas),
    [ROTAS_CONTAS.arquivadas]: () => Response.json(arquivadas),
    [ROTAS_CATEGORIAS.categorias]: () => Response.json(categorias),
    ...Object.fromEntries(
      Object.entries(extratos).map(([url, linhas]) => [url, () => Response.json(linhas)]),
    ),
    ...Object.fromEntries(
      Object.keys(doMes).map((mes) => [
        ROTAS_CARTOES.comprasPagas(mes),
        () => Response.json(comprasPagas),
      ]),
    ),
    ...Object.fromEntries(
      Object.entries(doMes).map(([mes, itens]) => [
        ROTAS_LANCAMENTOS.doMes(mes),
        () => Response.json(itens),
      ]),
    ),
  };
  for (const [url, rota] of Object.entries(extras)) {
    rotas[url] = registrar(url, rota);
  }

  const fetchMock = backendFalso(rotas);
  return { fetchMock, corpos };
}

/** URL do extrato, como a tela monta. */
export const urlExtrato = (contaId: string, mes: string) => ROTAS_LANCAMENTOS.extrato(contaId, mes);

/** Rota que responde de um jeito no GET e de outro nas escritas (mesma URL, método diferente). */
export function porMetodo(rotas: {
  GET?: Rota;
  POST?: Rota;
  PUT?: Rota;
  PATCH?: Rota;
  DELETE?: Rota;
}): Rota {
  return (init) => {
    const metodo = (init?.method ?? 'GET') as keyof typeof rotas;
    const rota = rotas[metodo];
    return rota ? rota(init) : new Response(null, { status: 405 });
  };
}
