import { useQuery } from '@tanstack/react-query';
import { listarCategorias } from '@/api/categorias';
import { CHAVES } from '@/lib/chavesConsulta';

/** Categorias ativas: as opções de categoria em qualquer tela. */
export function useCategorias() {
  return useQuery({ queryKey: CHAVES.categorias, queryFn: listarCategorias });
}
