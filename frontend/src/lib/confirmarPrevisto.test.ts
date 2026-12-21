import { textoConfirmar } from './confirmarPrevisto';

describe('confirmarPrevisto', () => {
  it('o botão é "Recebi" na receita, "Paguei" na despesa e "Confirmar na fatura" no cartão', () => {
    expect(textoConfirmar({ tipo: 'RECEITA', cartao: null })).toBe('Recebi');
    expect(textoConfirmar({ tipo: 'DESPESA', cartao: null })).toBe('Paguei');
    const cartao = { id: 'k-1', nome: 'Inter', arquivado: false };
    expect(textoConfirmar({ tipo: 'DESPESA', cartao })).toBe('Confirmar na fatura');
  });
});
