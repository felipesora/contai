import type { Conta, Lancamento } from '@/features/conta/api/contas';
import { contaFalsa, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import {
  perguntaMesmoDia,
  posicaoNaReferencia,
  rotuloDoTipo,
  saldoDisponivel,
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

  it('transferência sem o nome da outra conta diz só o sentido, pelo sinal', () => {
    expect(rotuloDoTipo(linha({ tipo: 'TRANSFERENCIA', valor: '-300.00' }))).toBe(
      'Transferência enviada',
    );
    expect(rotuloDoTipo(linha({ tipo: 'TRANSFERENCIA', valor: '300.00' }))).toBe(
      'Transferência recebida',
    );
  });
});

describe('transferência com a outra conta', () => {
  const transferencia = (valor: string, descricao: string | null = null) =>
    lancamentoFalso({
      tipo: 'TRANSFERENCIA',
      valor,
      descricao,
      transferenciaId: 't-1',
      outraConta: { id: 'c-2', nome: 'Inter' },
    });

  it('na origem diz "para", no destino diz "de"', () => {
    expect(rotuloDoTipo(transferencia('-300.00'))).toBe('Transferência para Inter');
    expect(rotuloDoTipo(transferencia('300.00'))).toBe('Transferência de Inter');
  });

  it('sem descrição, o título também diz a outra conta; com descrição, mantém a descrição', () => {
    expect(tituloDoLancamento(transferencia('-300.00'))).toBe('Transferência para Inter');
    expect(tituloDoLancamento(transferencia('-300.00', 'Reserva'))).toBe('Reserva');
  });
});

describe('perguntaMesmoDia', () => {
  it('diz o dia em que o saldo foi informado, e não "hoje"', () => {
    expect(perguntaMesmoDia('2026-12-05')).toBe(
      'Esse valor já estava no saldo que você informou em 05/12/2026?',
    );
  });
});
