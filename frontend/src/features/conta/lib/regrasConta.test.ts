import type { Conta, Lancamento } from '@/features/conta/api/contas';
import { contaFalsa, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import {
  perguntaMesmoDia,
  posicaoNaReferencia,
  rotuloDoTipo,
  saldoDisponivel,
  sentidoDaTransferencia,
  tituloDoLancamento,
} from './regrasConta';

describe('saldoDisponivel', () => {
  it('soma as contas sem investimento e sem erro de ponto flutuante', () => {
    const contas: Conta[] = [
      contaFalsa({ saldoAtual: '0.10' }),
      contaFalsa({ tipo: 'POUPANCA', saldoAtual: '0.20' }),
      contaFalsa({ tipo: 'INVESTIMENTO', produto: 'CDB', saldoAtual: '5000.00' }),
      contaFalsa({ tipo: 'DINHEIRO', saldoAtual: '-50.00' }),
    ];
    expect(saldoDisponivel(contas)).toBe('-49.70');
  });

  it('sem contas é zero', () => {
    expect(saldoDisponivel([])).toBe('0.00');
  });
});

describe('posicaoNaReferencia', () => {
  it('compara a data do lançamento com a data de referência', () => {
    expect(posicaoNaReferencia('2026-12-05', '2026-12-15')).toBe('antes');
    expect(posicaoNaReferencia('2026-12-15', '2026-12-15')).toBe('mesmoDia');
    expect(posicaoNaReferencia('2027-01-02', '2026-12-15')).toBe('depois');
  });
});

describe('tituloDoLancamento e rotuloDoTipo', () => {
  const linha = (dados: Partial<Lancamento>) => lancamentoFalso(dados);

  it('usa a descrição, ou o tipo quando não há descrição', () => {
    expect(tituloDoLancamento(linha({ descricao: 'Salário' }))).toBe('Salário');
    expect(tituloDoLancamento(linha({ tipo: 'DESPESA', valor: '-1.00', descricao: null }))).toBe(
      'Despesa',
    );
    expect(tituloDoLancamento(linha({ tipo: 'SALDO_INICIAL', descricao: 'Saldo inicial' }))).toBe(
      'Saldo inicial',
    );
  });

  it('diz o sentido da transferência pelo sinal', () => {
    expect(rotuloDoTipo(linha({ tipo: 'TRANSFERENCIA', valor: '-300.00' }))).toBe(
      'Transferência enviada',
    );
    expect(rotuloDoTipo(linha({ tipo: 'TRANSFERENCIA', valor: '300.00' }))).toBe(
      'Transferência recebida',
    );
  });
});

describe('perguntaMesmoDia', () => {
  it('diz o dia em que o saldo foi informado, e não "hoje"', () => {
    expect(perguntaMesmoDia('2026-12-05')).toBe(
      'Esse valor já estava no saldo que você informou em 05/12/2026?',
    );
  });
});

describe('sentidoDaTransferencia', () => {
  const outraConta = { id: 'c-2', nome: 'Reserva' };

  it('saída vai "para" a outra conta, entrada vem "de"', () => {
    expect(
      sentidoDaTransferencia(
        lancamentoFalso({
          tipo: 'TRANSFERENCIA',
          valor: '-300.00',
          transferenciaId: 't-1',
          outraConta,
        }),
      ),
    ).toBe('para Reserva');
    expect(
      sentidoDaTransferencia(
        lancamentoFalso({
          tipo: 'TRANSFERENCIA',
          valor: '300.00',
          transferenciaId: 't-1',
          outraConta,
        }),
      ),
    ).toBe('de Reserva');
  });

  it('não vale para o que não é transferência', () => {
    expect(
      sentidoDaTransferencia(lancamentoFalso({ tipo: 'DESPESA', valor: '-10.00' })),
    ).toBeNull();
  });
});
