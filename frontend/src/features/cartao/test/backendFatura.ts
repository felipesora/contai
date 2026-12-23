import type { Cartao, FaturaDaCompra } from '@/api/cartoes';
import { ROTAS_CARTOES, ROTAS_CATEGORIAS } from '@/api/rotas';
import type { Fatura, ItemDaFatura } from '@/features/cartao/api/faturas';
import { backendCartoes, cartaoFalso, faturaFalsa } from '@/features/cartao/test/backendCartoes';
import type { backendFalso } from '@/test/backendFalso';

type Rota = Parameters<typeof backendFalso>[0][string];

/** Por padrão, uma compra à vista de 100,00, em dezembro, na fatura de janeiro. */
export function itemFalso(dados: Partial<ItemDaFatura> = {}): ItemDaFatura {
  return {
    compraId: 'co-1',
    tipo: 'COMPRA',
    data: '2026-12-15',
    descricao: 'Mercado',
    parcela: 1,
    parcelas: 1,
    parcelasAnteriores: 0,
    valor: '-100.00',
    valorDaCompra: '-100.00',
    categoria: null,
    primeiraFatura: '2027-01',
    faturaEscolhida: false,
    ...dados,
  };
}

/** Por padrão, a de janeiro de 2027, aberta e vazia. */
export function faturaCompleta(dados: Partial<Fatura> = {}): Fatura {
  return {
    cartaoId: 'k-1',
    mesReferencia: '2027-01',
    situacao: 'ABERTA',
    fechamento: '2027-01-11',
    fechamentoAjustado: false,
    vencimento: '2027-01-18',
    vencimentoAjustado: false,
    creditoAnterior: '0.00',
    total: '-100.00',
    quitadaNaFatura: null,
    pagamento: null,
    itens: [],
    ...dados,
  };
}

const resumo = (mesReferencia: '2026-12' | '2027-01' | '2027-02') => ({
  mesReferencia,
  fechamento: `${mesReferencia}-11`,
  vencimento: `${mesReferencia}-18`,
  situacao: 'ABERTA' as const,
});

export const DESTINO_JANEIRO: FaturaDaCompra = {
  sugerida: resumo('2027-01'),
  opcoes: [resumo('2026-12'), resumo('2027-01'), resumo('2027-02')],
};

/** Backend das telas de fatura: um cartão, as faturas dadas (a lista sai delas) e duas categorias de despesa. */
export function backendFatura({
  faturas = [faturaCompleta()],
  destinos = {} as Record<string, FaturaDaCompra>,
  cartao = cartaoFalso() as Cartao,
  escritas = {} as Record<string, Rota>,
  extras = {} as Record<string, Rota>,
} = {}) {
  const rotas: Record<string, Rota> = {
    [ROTAS_CATEGORIAS.categorias]: () =>
      Response.json([
        { id: 'cat-1', nome: 'Casa', tipo: 'DESPESA', arquivada: false },
        { id: 'cat-2', nome: 'Lazer', tipo: 'DESPESA', arquivada: false },
        { id: 'cat-3', nome: 'Salário', tipo: 'RECEITA', arquivada: false },
      ]),
    [ROTAS_CARTOES.faturas('k-1')]: () =>
      Response.json(
        faturas.map(({ mesReferencia, situacao, quitadaNaFatura }) =>
          faturaFalsa({ mesReferencia, situacao, quitadaNaFatura }),
        ),
      ),
  };
  for (const fatura of faturas) {
    rotas[ROTAS_CARTOES.fatura('k-1', fatura.mesReferencia)] = () => Response.json(fatura);
  }
  const resultado = backendCartoes({
    ativos: [cartao],
    escritas,
    extras: { ...rotas, ...extras },
  });
  const padrao = resultado.fetchMock.getMockImplementation()!;
  resultado.fetchMock.mockImplementation(async (url, init) => {
    const data = /fatura-da-compra\?data=(.+)$/.exec(String(url))?.[1];
    if (data && !extras[String(url)]) return Response.json(destinos[data] ?? DESTINO_JANEIRO);
    return padrao(url, init);
  });
  return resultado;
}

/** Resposta das escritas de compra: o que as telas leem dela. */
export const compraSalva = (primeiraFatura = '2027-01', ultimaFatura = primeiraFatura) =>
  Response.json({ id: 'co-1', primeiraFatura, ultimaFatura });
