import type { ReactNode } from 'react';

export type TomDoSelo = 'neutro' | 'marca' | 'sucesso' | 'alerta' | 'erro';

const ESTILOS: Record<TomDoSelo, string> = {
  neutro: 'bg-fundo text-texto-suave',
  marca: 'bg-marca-fundo text-marca',
  sucesso: 'bg-sucesso-fundo text-sucesso',
  alerta: 'bg-alerta-fundo text-alerta',
  erro: 'bg-erro-fundo text-erro',
};

type Props = { tom: TomDoSelo; className?: string; children: ReactNode };

/** Etiqueta curta de situação. A situação vai escrita, nunca só na cor (WCAG 1.4.1). */
export function Selo({ tom, className = '', children }: Props) {
  return (
    <span
      className={`inline-block rounded-full px-2.5 py-0.5 text-xs font-semibold ${ESTILOS[tom]} ${className}`}
    >
      {children}
    </span>
  );
}
