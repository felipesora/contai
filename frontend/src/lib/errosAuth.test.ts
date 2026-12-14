import { ApiError } from '@/api/client';
import { mensagemErro, mensagemErroEntrar } from './errosAuth';

const erro = (status: number, mensagem = 'Mensagem do backend') =>
  new ApiError(status, { status, erro: 'Erro', mensagem });

describe('mensagemErroEntrar', () => {
  it('401 vira sempre a mensagem genérica', () => {
    expect(mensagemErroEntrar(erro(401, 'Outra coisa'))).toBe('E-mail ou senha inválidos.');
  });

  it('403 vira "Acesso bloqueado."', () => {
    expect(mensagemErroEntrar(erro(403))).toBe('Acesso bloqueado.');
  });

  it('429 pede para esperar', () => {
    expect(mensagemErroEntrar(erro(429))).toMatch(/Muitas tentativas/);
  });

  it('demais erros usam a mensagem da API', () => {
    expect(mensagemErroEntrar(erro(0, 'Não foi possível conectar à API'))).toBe(
      'Não foi possível conectar à API',
    );
  });
});

describe('mensagemErro', () => {
  it('usa a mensagem da API', () => {
    expect(mensagemErro(erro(422, 'Já existe uma conta com este e-mail.'))).toBe(
      'Já existe uma conta com este e-mail.',
    );
  });

  it('erro desconhecido tem mensagem genérica', () => {
    expect(mensagemErro(new Error('x'))).toBe('Algo deu errado. Tente de novo.');
  });
});
