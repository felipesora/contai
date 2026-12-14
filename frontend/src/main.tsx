import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { QueryClientProvider } from '@tanstack/react-query';
import { BrowserRouter } from 'react-router-dom';
import { definirAoPerderSessao } from '@/api/client';
import { MesProvider } from '@/hooks/MesProvider';
import { encerrarSessaoNoCache } from '@/hooks/useSessao';
import { queryClient } from '@/lib/queryClient';
import './index.css';
import App from './App.tsx';

definirAoPerderSessao(() => encerrarSessaoNoCache(queryClient));

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <MesProvider>
        <BrowserRouter>
          <App />
        </BrowserRouter>
      </MesProvider>
    </QueryClientProvider>
  </StrictMode>,
);