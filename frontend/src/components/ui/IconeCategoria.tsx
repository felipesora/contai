import { ICONE_NEUTRO, ICONES_DE_CATEGORIA } from '@/lib/iconesDeCategoria';
import { IconeDeTraco } from './Icones';

/** Só enfeite: o nome da categoria precisa estar escrito ao lado. Null é "Sem categoria". */
export function IconeCategoria({ nome }: { nome: string | null }) {
  const { d, cor } = (nome !== null && ICONES_DE_CATEGORIA.get(nome)) || ICONE_NEUTRO;
  return (
    <span
      aria-hidden="true"
      className={`grid size-10 shrink-0 place-items-center rounded-xl text-white ${cor}`}
    >
      <IconeDeTraco d={d} />
    </span>
  );
}
