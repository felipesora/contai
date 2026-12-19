import { normalizarTexto } from './texto';

describe('normalizarTexto', () => {
  it('tira acentos, cedilha, maiúsculas e espaços nas pontas', () => {
    expect(normalizarTexto('  Saúde ')).toBe('saude');
    expect(normalizarTexto('AÇÃO Pão')).toBe('acao pao');
  });
});
