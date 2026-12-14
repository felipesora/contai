import { z } from 'zod';
import { api } from '@/api/client';
import { ROTAS_ADMIN } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import { esquemaUsuario, type Situacao } from '@/features/auth/api/auth';
import type { AcaoAdmin } from '@/features/admin/lib/acoesUsuario';

const esquemaListaUsuarios = z.array(esquemaUsuario);

export async function listarUsuarios(situacao?: Situacao) {
  const filtro = situacao ? `?${new URLSearchParams({ situacao })}` : '';
  const dados = await api<unknown>(`${ROTAS_ADMIN.usuarios}${filtro}`);
  return validarResposta(esquemaListaUsuarios, dados);
}

export function executarAcao(idUsuario: string, acao: AcaoAdmin) {
  return api<void>(ROTAS_ADMIN.acaoUsuario(idUsuario, acao), { method: 'POST' });
}
