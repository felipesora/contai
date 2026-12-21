import { Suspense, useState, type ReactNode } from 'react';
import { matchPath, Outlet, useLocation } from 'react-router-dom';
import { Carregando } from '@/components/ui/Carregando';
import { Cabecalho } from './Cabecalho';
import { MenuLateral, type ItemMenu } from './MenuLateral';

// acoesDoCabecalho vem de fora (App): o layout é compartilhado e não importa de features (ADR 0020).
// rotasComMes também vem do App, que sabe quais telas usam o mês do topo.
type Props = {
  acoesDoCabecalho?: ReactNode;
  itensExtrasDoMenu?: ItemMenu[];
  /** Padrões do React Router, como "/contas/:contaId". */
  rotasComMes?: string[];
  /** Caminhos que casariam com um padrão, mas não usam o mês (ex.: "/contas/nova" e "/contas/:contaId"). */
  rotasSemMes?: string[];
};

/** Estrutura comum a todas as páginas; cada página aparece no <Outlet />. */
export function Layout({
  acoesDoCabecalho,
  itensExtrasDoMenu,
  rotasComMes = [],
  rotasSemMes = [],
}: Props) {
  const [menuAberto, setMenuAberto] = useState(false);
  const { pathname } = useLocation();
  const casa = (padrao: string) => matchPath(padrao, pathname) !== null;
  const comMes = rotasComMes.some(casa) && !rotasSemMes.some(casa);

  return (
    <div className="flex h-screen">
      <MenuLateral
        aberto={menuAberto}
        aoFechar={() => setMenuAberto(false)}
        itensExtras={itensExtrasDoMenu}
      />
      <div className="flex min-w-0 flex-1 flex-col">
        <Cabecalho
          aoAbrirMenu={() => setMenuAberto(true)}
          acoes={acoesDoCabecalho}
          comMes={comMes}
        />
        <main className="flex-1 overflow-y-auto p-6">
          <Suspense fallback={<Carregando />}>
            <Outlet />
          </Suspense>
        </main>
      </div>
    </div>
  );
}
