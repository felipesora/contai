import type { Conta } from '@/api/contas';
import { ROTAS_AUTH, ROTAS_CARTOES, ROTAS_CONTAS, ROTAS_PAINEL } from '@/api/rotas';
import type { GastoDaCategoria, MesDoAno, Saldos, Vencimento } from '@/features/painel/api/painel';
import { mesAtual, type Mes } from '@/lib/mes';
import { backendFalso } from '@/test/backendFalso';
import { usuarioFalso } from '@/test/usuarios';

type Rota = Parameters<typeof backendFalso>[0][string];

export function contaFalsa(dados: Partial<Conta> = {}): Conta {
  return {
    id: 'c-1',
    nome: 'Nubank',
    tipo: 'CORRENTE',
    instituicao: null,
    saldoInformado: '0.00',
    dataReferencia: '2020-01-01',
    arquivada: false,
    saldoAtual: '0.00',
    ...dados,
  };
}

/** Por padrão, o aluguel de janeiro de 2027, uma despesa na conta Nubank, ainda não atrasado. */
export function vencimentoFalso(dados: Partial<Vencimento> = {}): Vencimento {
  return {
    tipo: 'RECORRENCIA',
    atrasado: false,
    data: '2027-01-10',
    nome: 'Aluguel',
    movimento: 'DESPESA',
    valor: '-1500.00',
    conta: { id: 'c-1', nome: 'Nubank', arquivada: false },
    cartao: null,
    categoria: null,
    recorrenciaId: 'r-1',
    mesReferencia: '2027-01',
    acao: 'CONFIRMAR',
    ...dados,
  };
}

export function saldosFalsos(mes: Mes, dados: Partial<Saldos> = {}): Saldos {
  return {
    mes,
    saldoAtual: '1000.00',
    totalInvestido: '5000.00',
    rendimentoInvestido: '458.55',
    temInvestimentos: true,
    previsto: { saldo: '800.00', receitas: '300.00', despesas: '-400.00', faturas: '-100.00' },
    ...dados,
  };
}

/**
 * Os 12 meses do ano como a API manda: os que já começaram com zero, ou com o que vier em `dados`, e os futuros com
 * nulo.
 */
export function mesesFalsos(
  ano: number,
  dados: Partial<Record<Mes, Partial<MesDoAno>>> = {},
): MesDoAno[] {
  return Array.from({ length: 12 }, (_, i) => {
    const mes = `${ano}-${String(i + 1).padStart(2, '0')}` as Mes;
    const futuro = mes > mesAtual();
    return {
      mes,
      receitas: futuro ? null : '0.00',
      despesas: futuro ? null : '0.00',
      investimentos: futuro ? null : '0.00',
      ...dados[mes],
    };
  });
}

export function gastoFalso(
  nome: string | null,
  pago: string,
  previsto = '0.00',
  id = `cat-${nome}`,
): GastoDaCategoria {
  return { categoria: nome === null ? null : { id, nome }, pago, previsto };
}

/**
 * Backend falso do painel: o /me, as contas, os cartões (opções do "Confirmar na fatura") e os vencimentos. Os saldos de
 * cada mês vêm de `saldos`; sem ele, de `saldosFalsos`. Os meses do ano vêm de `meses` e os gastos de `gastos`; sem
 * eles, um ano zerado e nenhum gasto. `extras` acrescenta ou troca rotas; `corpos` guarda o JSON
 * enviado em cada escrita, por URL.
 */
export function backendPainel({
  contas = [contaFalsa()] as Conta[],
  vencimentos = [] as Vencimento[] | (() => Response),
  saldos = (mes: Mes): Response => Response.json(saldosFalsos(mes)),
  meses = (ano: number): Response => Response.json(mesesFalsos(ano)),
  gastos = ((): Response => Response.json([])) as (mes: Mes) => Response,
  extras = {} as Record<string, Rota>,
} = {}) {
  const corpos: Record<string, unknown> = {};
  const rotas: Record<string, Rota> = {
    [ROTAS_AUTH.me]: () => Response.json(usuarioFalso()),
    [ROTAS_CONTAS.contas]: () => Response.json(contas),
    [ROTAS_CARTOES.cartoes]: () => Response.json([]),
    [ROTAS_PAINEL.vencimentos]: () =>
      typeof vencimentos === 'function' ? vencimentos() : Response.json(vencimentos),
  };
  for (const [url, rota] of Object.entries(extras)) {
    rotas[url] = (init) => {
      if (init?.body) corpos[url] = JSON.parse(String(init.body));
      return rota(init);
    };
  }
  const fetchMock = backendFalso(rotas);
  const padrao = fetchMock.getMockImplementation()!;
  fetchMock.mockImplementation(async (url, init) => {
    const texto = String(url);
    if (rotas[texto]) return padrao(url, init);
    const mes = /\/api\/painel\/saldos\?mes=(\d{4}-\d{2})$/.exec(texto)?.[1] as Mes | undefined;
    if (mes) return saldos(mes);
    const ano = /\/api\/painel\/meses\?ano=(\d{4})$/.exec(texto)?.[1];
    if (ano) return meses(Number(ano));
    const mesDosGastos = /\/api\/painel\/gastos-por-categoria\?mes=(\d{4}-\d{2})$/.exec(texto)?.[1];
    if (mesDosGastos) return gastos(mesDosGastos as Mes);
    return padrao(url, init);
  });
  return { fetchMock, corpos };
}

/** Quantas vezes a tela pediu a URL com GET. */
export function buscas(fetchMock: ReturnType<typeof backendFalso>, url: string) {
  return fetchMock.mock.calls.filter(
    ([chamada, init]) => String(chamada) === url && (init?.method ?? 'GET') === 'GET',
  ).length;
}
