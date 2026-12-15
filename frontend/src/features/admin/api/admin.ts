import { z } from 'zod';
import { api } from '@/api/client';
import { ROTAS_ADMIN } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import { esquemaUsuario, type Situacao } from '@/features/auth/api/auth';
import type { AcaoAdmin } from '@/features/admin/lib/acoesUsuario';

/**
 * Um usuário na lista do ADMIN: o usuário de sempre mais `loginTravado`. O /api/auth/me não traz esse
 * campo de propósito (o travamento só interessa ao ADMIN), por isso o esquema é separado.
 */
export const esquemaUsuarioAdmin = esquemaUsuario.extend({ loginTravado: z.boolean() });

export type UsuarioAdmin = z.infer<typeof esquemaUsuarioAdmin>;

const esquemaListaUsuarios = z.array(esquemaUsuarioAdmin);

export async function listarUsuarios(situacao?: Situacao) {
  const filtro = situacao ? `?${new URLSearchParams({ situacao })}` : '';
  const dados = await api<unknown>(`${ROTAS_ADMIN.usuarios}${filtro}`);
  return validarResposta(esquemaListaUsuarios, dados);
}

const esquemaSenhaTemporaria = z.object({ senha: z.string().min(1) });

/**
 * Executa a ação. Só "senha-temporaria" devolve algo útil: a senha gerada, que o backend mostra
 * uma única vez (guarda só o hash).
 */
export async function executarAcao(idUsuario: string, acao: AcaoAdmin): Promise<string | null> {
  const dados = await api<unknown>(ROTAS_ADMIN.acaoUsuario(idUsuario, acao), { method: 'POST' });
  if (acao !== 'senha-temporaria') return null;
  return validarResposta(esquemaSenhaTemporaria, dados).senha;
}
