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