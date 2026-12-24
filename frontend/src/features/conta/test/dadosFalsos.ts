import type { Conta } from '@/api/contas';
import type { CompraPaga } from '@/features/conta/api/comprasPagas';
import type { Lancamento, LancamentoDoMes } from '@/features/conta/api/contas';

export function contaFalsa(dados: Partial<Conta> = {}): Conta {
  return {
    id: 'c-1',
    nome: 'Nubank',
    tipo: 'CORRENTE',
    instituicao: 'Nubank',
    saldoInformado: '4100.00',
    dataReferencia: '2026-12-15',
    arquivada: false,
    saldoAtual: '4100.00',
    ...dados,
  };
}

export function lancamentoFalso(dados: Partial<Lancamento> = {}): Lancamento {
  return {
    id: 'l-1',
    contaId: 'c-1',
    tipo: 'RECEITA',
    valor: '4000.00',
    data: '2026-12-05',
    descricao: 'Salário',
    transferenciaId: null,
    incluidoNoSaldoInicial: false,
    outraConta: null,
    categoria: null,
    natureza: null,
    produtoId: null,
    ...dados,
  };
}

/** Item de GET /api/lancamentos/do-mes; por padrão, uma receita sem categoria na conta Nubank. */
export function itemDoMesFalso(dados: Partial<LancamentoDoMes> = {}): LancamentoDoMes {
  return {
    id: 'l-1',
    transferenciaId: null,
    tipo: 'RECEITA',
    natureza: null,
    produtoId: null,
    incluidoNoSaldoDaConta: null,
    valor: '4000.00',
    data: '2026-12-05',
    descricao: 'Salário',
    conta: { id: 'c-1', nome: 'Nubank', arquivada: false },
    contaDestino: null,
    categoria: null,
    ...dados,
  };
}

/** Compra à vista de 50,00 no cartão Roxo, sem categoria, paga pela conta Nubank. */
export function compraPagaFalsa(dados: Partial<CompraPaga> = {}): CompraPaga {
  return {
    compraId: 'co-1',
    cartao: { id: 'k-1', nome: 'Roxo' },
    mesFatura: '2027-01',
    tipo: 'COMPRA',
    data: '2026-12-01',
    dataPagamento: '2026-12-18',
    descricao: 'Feira no cartão',
    parcela: 1,
    parcelas: 1,
    parcelasAnteriores: 0,
    valor: '-50.00',
    conta: { id: 'c-1', nome: 'Nubank', arquivada: false },
    categoria: null,
    ...dados,
  };
}
