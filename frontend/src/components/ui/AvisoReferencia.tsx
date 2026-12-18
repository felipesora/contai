import type { ReactNode } from 'react';

/** Caixa de aviso neutra (nem erro nem sucesso), para explicar o efeito de um lançamento. */
export function AvisoReferencia({ children }: { children: ReactNode }) {
  return (
    <div role="note" className="rounded-campo bg-alerta-fundo p-3 text-sm text-alerta">
      {children}
    </div>
  );
}
