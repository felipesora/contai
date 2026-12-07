import { useState } from 'react';
import { Outlet } from 'react-router-dom';
import { Cabecalho } from './Cabecalho';
import { MenuLateral } from './MenuLateral';

/** Estrutura comum a todas as páginas; cada página aparece no <Outlet />. */
export function Layout() {
  const [menuAberto, setMenuAberto] = useState(false);

  return (
    <div className="flex h-screen bg-slate-50 text-slate-900">
      <MenuLateral aberto={menuAberto} aoFechar={() => setMenuAberto(false)} />
      <div className="flex min-w-0 flex-1 flex-col">
        <Cabecalho aoAbrirMenu={() => setMenuAberto(true)} />
        <main className="flex-1 overflow-y-auto p-6">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
