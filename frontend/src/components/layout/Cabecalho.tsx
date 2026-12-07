import { SeletorMes } from './SeletorMes';

type Props = { aoAbrirMenu: () => void };

export function Cabecalho({ aoAbrirMenu }: Props) {
  return (
    <header className="flex h-14 items-center justify-between border-b border-slate-200 bg-white px-4">
      <button
        type="button"
        className="rounded-md px-2 py-1 text-xl text-slate-600 hover:bg-slate-100 md:invisible"
        onClick={aoAbrirMenu}
        aria-label="Abrir menu"
      >
        ☰
      </button>
      <SeletorMes />
    </header>
  );
}
