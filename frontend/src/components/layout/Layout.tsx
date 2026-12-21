import { Suspense, type ReactNode } from 'react';
import { Outlet } from 'react-router-dom';
import { Carregando } from '@/components/ui/Carregando';
import { BarraInferior } from './BarraInferior';
import type { ItemMenu } from './itensDoMenu';
import { MenuLateral } from './MenuLateral';

// Tudo isto vem de fora (App): o layout é compartilhado e não importa de features (ADR 0020).
type Props = {
  itensExtras?: ItemMenu[];
  /** Telas que se abrem pelo "Mais" do celular, além dos itens do menu. */
  outrasRotasDoMais?: string[];
  usuario: (recolhido: boolean) => ReactNode;
};

/**
 * Estrutura comum a todas as páginas; cada página aparece no <Outlet />.
 * - `dvh`, e não `screen`: no Safari do iPhone, 100vh passa por baixo da barra do navegador e esconderia a nossa.
 * - `relative` no main: os textos `sr-only` têm posição absoluta e, sem ele, escapam da área que rola e criam uma
 *   segunda barra de rolagem na página.
 */
export function Layout({ itensExtras = [], outrasRotasDoMais = [], usuario }: Props) {
  return (
    <div className="flex h-dvh flex-col pr-[env(safe-area-inset-right)] pl-[env(safe-area-inset-left)] md:flex-row">
      <MenuLateral itensExtras={itensExtras} usuario={usuario} />
      <main className="relative min-h-0 min-w-0 flex-1 overflow-y-auto">
        <div className="mx-auto max-w-7xl px-4 pt-5 pb-6 md:px-8 md:pt-6 md:pb-10">
          <Suspense fallback={<Carregando />}>
            <Outlet />
          </Suspense>
        </div>
      </main>
      <BarraInferior
        rotasDoMais={[...itensExtras.map((item) => item.para), ...outrasRotasDoMais]}
      />
    </div>
  );
}
