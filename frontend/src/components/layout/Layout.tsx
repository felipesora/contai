import { Suspense, useState, type ReactNode } from 'react';
import { Outlet } from 'react-router-dom';
import { Carregando } from '@/components/ui/Carregando';
import { Cabecalho } from './Cabecalho';
import { MenuLateral, type ItemMenu } from './MenuLateral';

// acoesDoCabecalho vem de fora (App): o layout é compartilhado e não importa de features (ADR 0020).
type Props = { acoesDoCabecalho?: ReactNode; itensExtrasDoMenu?: ItemMenu[] };

/** Estrutura comum a todas as páginas; cada página aparece no <Outlet />. */
export function Layout({ acoesDoCabecalho, itensExtrasDoMenu }: Props) {
  const [menuAberto, setMenuAberto] = useState(false);

  return (
    <div className="flex h-screen">
      <MenuLateral
        aberto={menuAberto}
        aoFechar={() => setMenuAberto(false)}
        itensExtras={itensExtrasDoMenu}
      />
      <div className="flex min-w-0 flex-1 flex-col">
        <Cabecalho aoAbrirMenu={() => setMenuAberto(true)} acoes={acoesDoCabecalho} />
        <main className="flex-1 overflow-y-auto p-6">
          <Suspense fallback={<Carregando />}>
            <Outlet />
          </Suspense>
        </main>
      </div>
    </div>
  );
}
