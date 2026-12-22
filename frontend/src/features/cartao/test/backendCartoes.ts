import type { Cartao, FaturaResumida } from '@/api/cartoes';
import type { Conta } from '@/api/contas';
import { ROTAS_AUTH, ROTAS_CARTOES, ROTAS_CONTAS } from '@/api/rotas';
import type { FaturaEmAberto } from '@/features/cartao/api/cartoes';
import { backendFalso } from '@/test/backendFalso';
import { usuarioFalso } from '@/test/usuarios';

type Rota = Parameters<typeof backendFalso>[0][string];

export function contaFalsa(dados: Partial<Conta> = {}): Conta {
  return {
    id: 'c-1',
    nome: 'Inter',
    tipo: 'CORRENTE',
    instituicao: null,
    produto: null,
    saldoInformado: '0.00',
    dataReferencia: '2026-12-01',
    arquivada: false,
    saldoAtual: '0.00',
    ...dados,
  };
}

export function faturaFalsa(dados: Partial<FaturaResumida> = {}): FaturaResumida {
  return {
    mesReferencia: '2027-01',
    fechamento: '2027-01-11',
    vencimento: '2027-01-18',
    situacao: 'ABERTA',
    total: '-350.00',
    quitadaNaFatura: null,
    ...dados,
  };
}

/** Por padrão, o Nubank: fecha dia 10, vence dia 17, sem limite e sem fatura a pagar. */
export function cartaoFalso(dados: Partial<Cartao> = {}): Cartao {
  return {
    id: 'k-1',
    nome: 'Nubank',
    arquivado: false,
    fechamento: { tipo: 'DIA_FIXO', numero: 10 },
    vencimento: { tipo: 'DIA_FIXO', numero: 17 },
    conta: { id: 'c-1', nome: 'Inter', arquivada: false },
    limite: null,
    faturaAtual: faturaFalsa(),
    aPagar: [],
    limiteDisponivel: null,
    ...dados,
  };
}

export const FATURA_ABERTA: FaturaEmAberto = {
  mesReferencia: '2027-01',
  fechamento: '2027-01-11',
  vencimento: '2027-01-18',
  situacao: 'ABERTA',
};

export const FATURA_FECHADA: FaturaEmAberto = {
  mesReferencia: '2026-12',
  fechamento: '2026-12-10',
  vencimento: '2026-12-21',
  situacao: 'FECHADA',
};

/**
 * Backend falso das telas de cartão: o /me de um usuário aprovado, as contas, os cartões ativos e os arquivados.
 * `datas` responde GET /api/cartoes/datas com quaisquer parâmetros; `corpos` guarda o JSON de cada escrita, por
 * "MÉTODO url"; `escritas` troca a resposta de uma delas.
 */
export function backendCartoes({
  contas = [contaFalsa()] as Conta[],
  ativos = [] as Cartao[],
  arquivados = [] as Cartao[],
  datas = (() => Response.json([FATURA_ABERTA])) as Rota,
  escritas = {} as Record<string, Rota>,
  extras = {} as Record<string, Rota>,
} = {}) {
  const corpos: Record<string, unknown> = {};
  const fetchMock = backendFalso({
    [ROTAS_AUTH.me]: () => Response.json(usuarioFalso()),
    [ROTAS_CONTAS.contas]: () => Response.json(contas),
    [ROTAS_CARTOES.cartoes]: () => Response.json(ativos),
    [ROTAS_CARTOES.arquivados]: () => Response.json(arquivados),
    ...extras,
  });
  const padrao = fetchMock.getMockImplementation()!;
  fetchMock.mockImplementation(async (url, init) => {
    const chave = `${init?.method ?? 'GET'} ${String(url)}`;
    if (escritas[chave]) {
      if (init?.body) corpos[chave] = JSON.parse(String(init.body));
      return escritas[chave](init);
    }
    if (chave.startsWith('GET /api/cartoes/datas?')) return datas(init);
    return padrao(url, init);
  });
  const buscasDeDatas = () =>
    fetchMock.mock.calls.map(([url]) => String(url)).filter((url) => url.includes('/datas?'));
  return { fetchMock, corpos, buscasDeDatas };
}
