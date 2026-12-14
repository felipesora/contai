import { api, ApiError } from './client';
import { ROTAS_AUTH } from './rotas';

export type Papel = 'USUARIO' | 'ADMIN';
export type Situacao = 'PENDENTE' | 'APROVADO' | 'RECUSADO' | 'BLOQUEADO';

export type Usuario = {
  id: string;
  nome: string;
  email: string;
  papel: Papel;
  situacao: Situacao;
  senhaTemporaria: boolean;
  criadoEm: string;
};

export async function buscarSessao(): Promise<Usuario | null> {
  try {
    return await api<Usuario>(ROTAS_AUTH.me);
  } catch (erro) {
    if (erro instanceof ApiError && erro.status === 401) return null;
    throw erro;
  }
}
export type DadosEntrar = { email: string; senha: string };
export type DadosCadastro = { nome: string; email: string; senha: string };

export function entrar(dados: DadosEntrar) {
  return api<void>(ROTAS_AUTH.login, { method: 'POST', body: JSON.stringify(dados) });
}

export function cadastrar(dados: DadosCadastro) {
  return api<void>(ROTAS_AUTH.cadastro, { method: 'POST', body: JSON.stringify(dados) });
}
