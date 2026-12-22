import { IconeDeTraco } from './Icones';

/** O quadrado colorido no começo das linhas e dos cards. Só enfeite: o que ele diz precisa estar escrito ao lado. */
export function BlocoDeIcone({ d, cor }: { d: string; cor: string }) {
  return (
    <span
      aria-hidden="true"
      className={`grid size-10 shrink-0 place-items-center rounded-xl text-white ${cor}`}
    >
      <IconeDeTraco d={d} />
    </span>
  );
}
