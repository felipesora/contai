import type { UsuarioAdmin } from '@/features/admin/api/admin';
import { normalizarTexto } from '@/lib/texto';

/**
 * Filtra no navegador, porque a API devolve a lista inteira, sem paginação. Texto vazio não filtra.
 */
export function filtrarUsuarios(usuarios: UsuarioAdmin[], texto: string): UsuarioAdmin[] {
  const busca = normalizarTexto(texto);
  if (!busca) return usuarios;
  return usuarios.filter(
    (u) => normalizarTexto(u.nome).includes(busca) || normalizarTexto(u.email).includes(busca),
  );
}
