import type { ReactNode } from 'react';
import { SeletorMes } from './SeletorMes';

/** `comMes`: só nas telas em que o mês muda o que aparece; nas outras, o seletor não faria nada. */
type Props = { aoAbrirMenu: () => void; acoes?: ReactNode; comMes: boolean };

export function Cabecalho({ aoAbrirMenu, acoes, comMes }: Props) {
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
      {comMes ? <SeletorMes /> : <span />}
      {acoes}
    </header>
  );
}
