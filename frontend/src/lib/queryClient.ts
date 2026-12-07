import { QueryClient } from '@tanstack/react-query';

// retry: 1 → tenta de novo uma vez antes de mostrar erro (o padrão é 3, lento demais
// quando o backend está fora do ar).
export const queryClient = new QueryClient({
  defaultOptions: { queries: { retry: 1 } },
});
