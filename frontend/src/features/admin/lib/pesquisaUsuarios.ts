import type { UsuarioAdmin } from '@/features/admin/api/admin';

/** Sem acento, em minúsculas e sem espaço nas pontas: "  João " e "joao" ficam iguais. */
function normalizar(texto: string): string {
  return texto
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()
    .trim();
}

/**
 * Filtra no navegador, porque a API devolve a lista inteira, sem paginação. Texto vazio não filtra.
 */
export function filtrarUsuarios(usuarios: UsuarioAdmin[], texto: string): UsuarioAdmin[] {
  const busca = normalizar(texto);
  if (!busca) return usuarios;
  return usuarios.filter(
    (u) => normalizar(u.nome).includes(busca) || normalizar(u.email).includes(busca),
  );
}
