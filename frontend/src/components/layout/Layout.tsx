import { Suspense, useLayoutEffect, useRef, type ReactNode } from 'react';
import { Outlet, useLocation } from 'react-router-dom';
import { Carregando } from '@/components/ui/Carregando';
import { ErroDeTela } from '@/components/ui/ErroDeTela';
import { BarraInferior } from './BarraInferior';
import type { ItemMenu } from './itensDoMenu';
import { MenuLateral } from './MenuLateral';

// Tudo isto vem de fora (App): o layout é compartilhado e não importa de features (ADR 0020).
type Props = {
  itensExtras?: ItemMenu[];
  usuario: (recolhido: boolean) => ReactNode;
};

/**
 * Estrutura comum a todas as páginas; cada página aparece no <Outlet />.
 * - `dvh`, e não `screen`: no Safari do iPhone, 100vh passa por baixo da barra do navegador e esconderia a nossa.
 * - `relative` no main: os textos `sr-only` têm posição absoluta e, sem ele, escapam da área que rola e criam uma
 *   segunda barra de rolagem na página.
 * - `overflow-x-hidden` no main: só com o overflow-y, o CSS libera também a rolagem lateral, e no celular a tela andaria
 *   para os lados com o dedo.
 */
export function Layout({ itensExtras = [], usuario }: Props) {
  // Quem rola é o main, e não a janela: sem isto, a tela nova abriria na altura em que a anterior estava. Só o
  // pathname conta: filtro e mês ficam na query string, e mudar um deles não pode fazer a página pular.
  const { pathname } = useLocation();
  const main = useRef<HTMLElement>(null);
  useLayoutEffect(() => {
    if (main.current) main.current.scrollTop = 0;
  }, [pathname]);

  return (
    <div className="flex h-dvh flex-col pt-[env(safe-area-inset-top)] pr-[env(safe-area-inset-right)] pl-[env(safe-area-inset-left)] md:flex-row">
      <MenuLateral itensExtras={itensExtras} usuario={usuario} />
      <main
        ref={main}
        className="relative min-h-0 min-w-0 flex-1 overflow-x-hidden overflow-y-auto"
      >
        <div className="mx-auto max-w-7xl px-4 pt-5 pb-6 md:px-8 md:pt-6 md:pb-10">
          {/* Aqui, e não só no App: assim o menu continua na tela quando uma página falha */}
          <ErroDeTela tela={pathname}>
            <Suspense fallback={<Carregando />}>
              <Outlet />
            </Suspense>
          </ErroDeTela>
        </div>
      </main>
      <BarraInferior rotasDoMais={itensExtras.map((item) => item.para)} />
    </div>
  );
}
