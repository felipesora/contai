import type { ReactNode } from 'react';

/** Caixa neutra, para explicar um estado ou o que uma ação vai fazer. O que pede atenção usa `AvisoReferencia`. */
export function Nota({ children }: { children: ReactNode }) {
  return (
    <div
      role="note"
      className="rounded-campo border border-borda bg-fundo p-3 text-sm text-texto-suave"
    >
      {children}
    </div>
  );
}
