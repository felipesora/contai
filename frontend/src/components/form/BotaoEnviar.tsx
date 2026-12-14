import type { ReactNode } from 'react';

type Props = { enviando: boolean; textoEnviando: string; children: ReactNode };

export function BotaoEnviar({ enviando, textoEnviando, children }: Props) {
  return (
    <button
      type="submit"
      disabled={enviando}
      className="mt-1.5 h-13 w-full rounded-xl bg-marca text-base font-semibold text-white transition-colors hover:bg-marca-escura disabled:cursor-wait disabled:opacity-70"
    >
      {enviando ? textoEnviando : children}
    </button>
  );
}
