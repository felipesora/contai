import { VISUAL_PADRAO, visualDoCartao } from './visualDoCartao';

const fundo = (nome: string) => visualDoCartao(nome).fundo;

describe('visualDoCartao', () => {
  it('reconhece o banco com ou sem acento, em qualquer caixa e com outras palavras', () => {
    expect(fundo('Nubank')).toBe('#820ad1');
    expect(fundo('Itaú')).toBe('#ec7000');
    expect(fundo('  ITAU da Maria ')).toBe('#ec7000');
    expect(fundo('Cartão Banco do Brasil')).toBe('#fcea10');
    expect(fundo('Inter-Black')).toBe('#ff7a00');
  });

  it('só vale palavra inteira', () => {
    expect(visualDoCartao('Internacional')).toEqual(VISUAL_PADRAO);
    expect(visualDoCartao('Nuban')).toEqual(VISUAL_PADRAO);
  });

  it('com dois bancos, ganha o que aparece primeiro', () => {
    expect(fundo('Santander, antigo Nubank')).toBe('#e00000');
  });

  it('sem nome ou com nome que não é de banco, usa a cor do ContAI', () => {
    expect(visualDoCartao('')).toEqual(VISUAL_PADRAO);
    expect(visualDoCartao('Cartão da loja')).toEqual(VISUAL_PADRAO);
  });
});
