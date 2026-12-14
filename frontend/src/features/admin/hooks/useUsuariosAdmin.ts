import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { executarAcao, listarUsuarios } from '@/features/admin/api/admin';
import type { AcaoAdmin, FiltroSituacao } from '@/features/admin/lib/acoesUsuario';

const CHAVE_USUARIOS_ADMIN = ['admin', 'usuarios'] as const;

export function useUsuariosAdmin(filtro: FiltroSituacao) {
  return useQuery({
    queryKey: [...CHAVE_USUARIOS_ADMIN, filtro],
    queryFn: () => listarUsuarios(filtro === 'TODOS' ? undefined : filtro),
  });
}

// Depois de uma ação, as listas de todas as situações mudam: invalida todas.
export function useAcaoAdmin() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ idUsuario, acao }: { idUsuario: string; acao: AcaoAdmin }) =>
      executarAcao(idUsuario, acao),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CHAVE_USUARIOS_ADMIN }),
  });
}
