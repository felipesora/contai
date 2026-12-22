import type { ReactNode } from 'react';

type Props = { rotulo: string; children: ReactNode; dica?: string };

/** Dado que não muda nesta tela. É texto, e não um campo travado, que receberia o foco e pareceria aceitar digitação. */
export function DadoFixo({ rotulo, children, dica }: Props) {
  return (
    <div className="flex flex-col gap-1 text-sm">
      <dl className="flex flex-col gap-1">
        <dt className="text-texto-suave">{rotulo}</dt>
        <dd className="text-base font-semibold break-words text-texto">{children}</dd>
      </dl>
      {dica && <p className="text-texto-suave">{dica}</p>}
    </div>
  );
}
