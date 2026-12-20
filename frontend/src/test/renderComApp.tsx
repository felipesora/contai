import type { ReactElement } from 'react';
import { render } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, type InitialEntry } from 'react-router-dom';
import { MesProvider } from '@/hooks/MesProvider';

/**
 * Renderiza com os mesmos providers do main.tsx, mas com:
 * - MemoryRouter, para escolher a rota inicial sem navegador;
 * - QueryClient novo e sem retry, para cada teste começar limpo e falhar rápido.
 */
export function renderComApp(ui: ReactElement, { rota = '/' }: { rota?: InitialEntry } = {}) {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <MesProvider>
        <MemoryRouter initialEntries={[rota]}>{ui}</MemoryRouter>
      </MesProvider>
    </QueryClientProvider>,
  );
}
