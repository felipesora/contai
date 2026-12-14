import type { ReactNode } from 'react';
import { SeletorMes } from './SeletorMes';

type Props = { aoAbrirMenu: () => void; acoes?: ReactNode };

export function Cabecalho({ aoAbrirMenu, acoes }: Props) {
  return (
    <header className="flex h-14 items-center justify-between gap-2 border-b border-borda bg-superficie px-4">
      <button
        type="button"
        className="rounded-md px-2 py-1 text-xl text-texto-suave hover:bg-fundo md:invisible"
        onClick={aoAbrirMenu}
        aria-label="Abrir menu"
      >
        ☰
      </button>
      <SeletorMes />
      {acoes}
    </header>
  );
}
