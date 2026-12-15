import { ApiError, type CampoErro } from '@/api/client';
import { errosDeCampo, mensagemErro } from './errosApi';

const erro = (status: number, mensagem = 'Mensagem do backend', campos?: CampoErro[]) =>
  new ApiError(status, { status, erro: 'Erro', mensagem, campos });

describe('mensagemErro', () => {
  it('usa a mensagem da API', () => {
    expect(mensagemErro(erro(422, 'Já existe uma conta com este e-mail.'))).toBe(
      'Já existe uma conta com este e-mail.',
    );
  });

  it('429 pede para esperar', () => {
    expect(mensagemErro(erro(429))).toMatch(/Muitas tentativas/);
  });

  it('erro desconhecido tem mensagem genérica', () => {
    expect(mensagemErro(new Error('x'))).toBe('Algo deu errado. Tente de novo.');
  });
});

describe('errosDeCampo', () => {
  type Form = { nome: string; email: string };

  it('devolve só os campos que existem no formulário', () => {
    const resposta = erro(400, 'Dados inválidos', [
      { campo: 'email', mensagem: 'E-mail recusado.' },
      { campo: 'outro', mensagem: 'Campo que a tela não tem.' },
    ]);

    expect(errosDeCampo<Form>(resposta, ['nome', 'email'])).toEqual([
      { campo: 'email', mensagem: 'E-mail recusado.' },
    ]);
  });

  it('erro sem campos devolve lista vazia', () => {
    expect(errosDeCampo<Form>(new Error('x'), ['nome'])).toEqual([]);
  });
});
