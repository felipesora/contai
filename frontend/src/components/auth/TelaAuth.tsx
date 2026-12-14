import type { ReactNode } from 'react';

type Props = { titulo: string; children: ReactNode };

/** Moldura das telas fora do app (login, cadastro, situação): cartão centralizado. */
export function TelaAuth({ titulo, children }: Props) {
  return (
    <main className="flex min-h-screen items-center justify-center bg-slate-50 p-4 text-slate-900">
      <section className="w-full max-w-sm space-y-6 rounded-lg border border-slate-200 bg-white p-6 shadow-sm">
        <div>
          <p className="text-xl font-bold text-emerald-700">ContAI</p>
          <h1 className="mt-2 text-2xl font-bold">{titulo}</h1>
        </div>
        {children}
      </section>
    </main>
  );
}