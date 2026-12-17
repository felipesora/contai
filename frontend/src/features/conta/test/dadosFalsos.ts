import type { Conta, Lancamento } from '@/features/conta/api/contas';

export function contaFalsa(dados: Partial<Conta> = {}): Conta {
  return {
    id: 'c-1',
    nome: 'Nubank',
    tipo: 'CORRENTE',
    instituicao: 'Nubank',
    produto: null,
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
    ...dados,
  };
}
