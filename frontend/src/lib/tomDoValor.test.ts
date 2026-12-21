import { tomDoTipo } from './tomDoValor';

describe('tomDoTipo', () => {
  it('receita verde, despesa e pagamento de fatura vermelhos, o resto neutro', () => {
    expect(tomDoTipo('RECEITA')).toBe('receita');
    expect(tomDoTipo('DESPESA')).toBe('despesa');
    expect(tomDoTipo('PAGAMENTO_FATURA')).toBe('despesa');
    expect(tomDoTipo('TRANSFERENCIA')).toBe('neutro');
    expect(tomDoTipo('SALDO_INICIAL')).toBe('neutro');
  });
});
