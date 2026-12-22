import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { QueryClientProvider } from '@tanstack/react-query';
import { BrowserRouter } from 'react-router-dom';
import { definirAoPerderSessao } from '@/api/client';
import { MesProvider } from '@/hooks/MesProvider';
import { encerrarSessaoNoCache } from '@/features/auth/hooks/useSessao';
import { ouvirInstalacao } from '@/lib/instalacao';
import { queryClient } from '@/lib/queryClient';
import { ouvirVersaoNova } from '@/lib/versaoNova';
import '@fontsource/inter/latin-400.css';
import '@fontsource/inter/latin-500.css';
import '@fontsource/inter/latin-600.css';
import '@fontsource/inter/latin-800.css';
import './index.css';
import App from './App.tsx';

ouvirVersaoNova();
ouvirInstalacao();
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
