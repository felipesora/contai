import { NavLink } from 'react-router-dom';

const itens = [
  { para: '/', rotulo: 'Dashboard' },
  { para: '/lancamentos', rotulo: 'Lançamentos' },
  { para: '/contas', rotulo: 'Contas' },
  { para: '/cartoes', rotulo: 'Cartões' },
  { para: '/categorias', rotulo: 'Categorias' },
];

type Props = { aberto: boolean; aoFechar: () => void };

/**
 * No desktop (md+) fica fixo ao lado do conteúdo.
 * No celular vira gaveta: escondido à esquerda e desliza quando `aberto`.
 */
export function MenuLateral({ aberto, aoFechar }: Props) {
  return (
    <>
      {aberto && (
        <div
          className="fixed inset-0 z-20 bg-black/40 md:hidden"
          onClick={aoFechar}
          aria-hidden="true"
        />
      )}
      <nav
        aria-label="Menu principal"
        className={`fixed inset-y-0 left-0 z-30 w-60 border-r border-slate-200 bg-white p-4 transition-transform md:static md:translate-x-0 ${
          aberto ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <p className="mb-6 px-3 text-xl font-bold text-emerald-700">ContAI</p>
        <ul className="space-y-1">
          {itens.map((item) => (
            <li key={item.para}>
              <NavLink
                to={item.para}
                end={item.para === '/'}
                onClick={aoFechar}
                className={({ isActive }) =>
                  `block rounded-md px-3 py-2 text-sm font-medium ${
                    isActive
                      ? 'bg-emerald-50 text-emerald-700'
                      : 'text-slate-600 hover:bg-slate-100'
                  }`
                }
              >
                {item.rotulo}
              </NavLink>
            </li>
          ))}
        </ul>
      </nav>
    </>
  );
}
