import { ICONE_NEUTRO, ICONES_DE_CATEGORIA } from '@/lib/iconesDeCategoria';
import { BlocoDeIcone } from './BlocoDeIcone';

/** Só enfeite: o nome da categoria precisa estar escrito ao lado. Null é "Sem categoria". */
export function IconeCategoria({ nome }: { nome: string | null }) {
  return <BlocoDeIcone {...((nome !== null && ICONES_DE_CATEGORIA.get(nome)) || ICONE_NEUTRO)} />;
}
