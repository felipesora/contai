import { z } from 'zod';
import { api, ApiError } from '@/api/client';
import { ROTAS_AUTH } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';

export const esquemaUsuario = z.object({
  id: z.string(),
  nome: z.string(),
  email: z.string(),
  papel: z.enum(['USUARIO', 'ADMIN']),
  situacao: z.enum(['PENDENTE', 'APROVADO', 'RECUSADO', 'BLOQUEADO']),
  senhaTemporaria: z.boolean(),
  criadoEm: z.string(),
});

export type Usuario = z.infer<typeof esquemaUsuario>;
export type Papel = Usuario['papel'];
export type Situacao = Usuario['situacao'];

export type DadosEntrar = { email: string; senha: string };
export type DadosCadastro = { nome: string; email: string; senha: string };

export async function buscarSessao(): Promise<Usuario | null> {
  try {
    return validarResposta(esquemaUsuario, await api<unknown>(ROTAS_AUTH.me));
  } catch (erro) {
    if (erro instanceof ApiError && erro.status === 401) return null;
    throw erro;
  }
}

export function entrar(dados: DadosEntrar) {
  return api<void>(ROTAS_AUTH.login, { method: 'POST', body: JSON.stringify(dados) });
}

export function cadastrar(dados: DadosCadastro) {
  return api<void>(ROTAS_AUTH.cadastro, { method: 'POST', body: JSON.stringify(dados) });
}

export type DadosTrocarSenha = { senhaAtual: string; novaSenha: string };

export function trocarSenha(dados: DadosTrocarSenha) {
  return api<void>(ROTAS_AUTH.trocarSenha, { method: 'POST', body: JSON.stringify(dados) });
}

export function solicitarAcesso() {
  return api<void>(ROTAS_AUTH.solicitarAcesso, { method: 'POST' });
}

export function sair() {
  return api<void>(ROTAS_AUTH.logout, { method: 'POST' });
}
