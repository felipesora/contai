import {
  esquemaAlterarSenha,
  esquemaCadastro,
  esquemaSenhaNova,
  esquemaTrocarSenha,
} from './esquemasAuth';

function erroDaSenha(senha: string) {
  return esquemaSenhaNova.safeParse(senha).error?.issues[0]?.message;
}

describe('esquemaSenhaNova', () => {
  it('recusa menos de 10 caracteres', () => {
    expect(erroDaSenha('123456789')).toBe('A senha precisa ter no mínimo 10 caracteres.');
  });

  it('aceita 10 caracteres', () => {
    expect(erroDaSenha('1234567890')).toBeUndefined();
  });

  it('conta emoji como um caractere, como o backend (code points)', () => {
    expect(erroDaSenha('😀'.repeat(9))).toBeDefined();
    expect(erroDaSenha('😀'.repeat(10))).toBeUndefined();
  });

  it('limita em 72 bytes, não em 72 caracteres', () => {
    expect(erroDaSenha('ç'.repeat(36))).toBeUndefined();
    expect(erroDaSenha('ç'.repeat(37))).toBe(
      'A senha pode ter no máximo 72 bytes. Use uma senha mais curta.',
    );
  });
});

describe('esquemaCadastro', () => {
  it('recusa nome só com espaços e e-mail inválido', () => {
    const resultado = esquemaCadastro.safeParse({
      nome: '   ',
      email: 'nao-e-email',
      senha: '1234567890',
      confirmacaoSenha: '1234567890',
    });
    const mensagens = resultado.error?.issues.map((i) => i.message);
    expect(mensagens).toEqual(['Informe seu nome.', 'Informe um e-mail válido.']);
  });
});

describe('confirmação de senha', () => {
  it('aponta o erro no campo de confirmação quando as senhas diferem', () => {
    const resultado = esquemaCadastro.safeParse({
      nome: 'Ana',
      email: 'ana@exemplo.com',
      senha: '1234567890',
      confirmacaoSenha: '1234567899',
    });
    expect(resultado.error?.issues).toMatchObject([
      { path: ['confirmacaoSenha'], message: 'As senhas não conferem.' },
    ]);
  });
});

describe('esquemaTrocarSenha', () => {
  it('aplica as regras de senha nova', () => {
    const resultado = esquemaTrocarSenha.safeParse({
      senhaAtual: 'temporaria',
      novaSenha: 'curta',
      confirmacaoSenha: 'curta',
    });
    expect(resultado.error?.issues[0]).toMatchObject({
      path: ['novaSenha'],
      message: 'A senha precisa ter no mínimo 10 caracteres.',
    });
  });

  it('exige que a confirmação confira', () => {
    const resultado = esquemaTrocarSenha.safeParse({
      senhaAtual: 'temporaria',
      novaSenha: 'senha-nova-123',
      confirmacaoSenha: 'senha-nova-124',
    });
    expect(resultado.error?.issues).toMatchObject([
      { path: ['confirmacaoSenha'], message: 'As senhas não conferem.' },
    ]);
  });
});

describe('senha atual vazia', () => {
  const vazia = { senhaAtual: '', novaSenha: 'senha-nova-123', confirmacaoSenha: 'senha-nova-123' };

  it('na troca obrigatória pede a senha temporária', () => {
    expect(esquemaTrocarSenha.safeParse(vazia).error?.issues[0]?.message).toBe(
      'Informe a senha temporária.',
    );
  });

  it('na troca por vontade própria pede a senha atual', () => {
    expect(esquemaAlterarSenha.safeParse(vazia).error?.issues[0]?.message).toBe(
      'Informe a senha atual.',
    );
  });
});
