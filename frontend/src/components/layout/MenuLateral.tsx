import { NavLink } from 'react-router-dom';
import { Logo } from '@/components/ui/Logo';

export type ItemMenu = { para: string; rotulo: string };

const ITENS: ItemMenu[] = [
  { para: '/', rotulo: 'Dashboard' },
  { para: '/lancamentos', rotulo: 'Lançamentos' },
  { para: '/recorrencias', rotulo: 'Recorrências' },
  { para: '/contas', rotulo: 'Contas' },
  { para: '/cartoes', rotulo: 'Cartões' },
  { para: '/categorias', rotulo: 'Categorias' },
];

type Props = { aberto: boolean; aoFechar: () => void; itensExtras?: ItemMenu[] };

/**
 * No desktop (md+) fica fixo ao lado do conteúdo.
 * No celular vira gaveta: escondido à esquerda e desliza quando `aberto`.
 */
export function MenuLateral({ aberto, aoFechar, itensExtras = [] }: Props) {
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
        className={`fixed inset-y-0 left-0 z-30 w-60 border-r border-borda bg-superficie p-4 transition-transform md:static md:translate-x-0 ${
          aberto ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <Logo className="mb-8 h-10 px-2" />
        <ul className="space-y-1">
          {[...ITENS, ...itensExtras].map((item) => (
            <li key={item.para}>
              <NavLink
                to={item.para}
                end={item.para === '/'}
                onClick={aoFechar}
                className={({ isActive }) =>
                  `block rounded-md px-3 py-2 text-sm font-medium ${
                    isActive
                      ? 'bg-marca/10 text-marca'
                      : 'text-texto-suave hover:bg-fundo hover:text-texto'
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
