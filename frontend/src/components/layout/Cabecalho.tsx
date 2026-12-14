import { SeletorMes } from './SeletorMes';

type Props = { aoAbrirMenu: () => void };

export function Cabecalho({ aoAbrirMenu }: Props) {
  return (
    <header className="flex h-14 items-center justify-between border-b border-borda bg-superficie px-4">
      <button
        type="button"
        className="rounded-md px-2 py-1 text-xl text-texto-suave hover:bg-fundo md:invisible"
        onClick={aoAbrirMenu}
        aria-label="Abrir menu"
      >
        ☰
      </button>
      <SeletorMes />
    </header>
  );
}
