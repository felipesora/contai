import { QueryClient } from '@tanstack/react-query';
import { ApiError } from '@/api/client';

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      // Voltar a uma tela já vista mostra o que está guardado na hora, sem "Carregando…": por 30 min o cache fica,
      // e por 30 s nem busca de novo. Quem grava invalida o que mudou, então salvar não deixa dado velho.
      gcTime: 30 * 60 * 1000,
      staleTime: 30 * 1000,
      retry: (falhas, erro) => {
        if (erro instanceof ApiError && erro.status >= 400 && erro.status < 500) return false;
        return falhas < 1;
      },
    },
  },
});
