import type { ReactNode } from 'react';

type Props = { enviando: boolean; textoEnviando: string; children: ReactNode };

export function BotaoEnviar({ enviando, textoEnviando, children }: Props) {
  return (
    <button
      type="submit"
      disabled={enviando}
      className="w-full rounded-md bg-emerald-700 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-800 disabled:opacity-60"
    >
      {enviando ? textoEnviando : children}
    </button>
  );
}