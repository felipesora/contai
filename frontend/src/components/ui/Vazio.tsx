import type { ReactNode } from 'react';

/** Estado vazio de uma lista. */
export function Vazio({ children }: { children: ReactNode }) {
  return (
    <div className="rounded-2xl border border-dashed border-borda p-8 text-center text-texto-suave">
      {children}
    </div>
  );
}
