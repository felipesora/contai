import { QueryClient } from '@tanstack/react-query';
import { ApiError } from '@/api/client';

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: (falhas, erro) => {
        if (erro instanceof ApiError && erro.status >= 400 && erro.status < 500) return false;
        return falhas < 1;
      },
    },
  },
});
