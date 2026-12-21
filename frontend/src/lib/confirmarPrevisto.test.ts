import { DICA_CONFIRMAR_NO_CARTAO, dicaConfirmar, textoConfirmar } from './confirmarPrevisto';

describe('confirmarPrevisto', () => {
  it('o botão é "Recebi" na receita, "Paguei" na despesa e "Confirmar na fatura" no cartão', () => {
    expect(textoConfirmar({ tipo: 'RECEITA', cartao: null })).toBe('Recebi');
    expect(textoConfirmar({ tipo: 'DESPESA', cartao: null })).toBe('Paguei');
    const cartao = { id: 'k-1', nome: 'Inter', arquivado: false };
    expect(textoConfirmar({ tipo: 'DESPESA', cartao })).toBe('Confirmar na fatura');
  });

  it('a dica diz o que o botão faz', () => {
    expect(dicaConfirmar({ tipo: 'RECEITA', cartao: null })).toBe(
      'Confirma que o dinheiro entrou e cria o lançamento.',
    );
    expect(dicaConfirmar({ tipo: 'DESPESA', cartao: null })).toBe(
      'Confirma que essa conta foi paga e cria o lançamento.',
    );
    const cartao = { id: 'k-1', nome: 'Inter', arquivado: false };
    expect(dicaConfirmar({ tipo: 'DESPESA', cartao })).toBe(DICA_CONFIRMAR_NO_CARTAO);
  });
});
