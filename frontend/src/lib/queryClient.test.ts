import { queryClient } from './queryClient';

describe('queryClient', () => {
  it('guarda o cache por 30 minutos e não busca de novo por 30 segundos', () => {
    const { queries } = queryClient.getDefaultOptions();
    expect(queries?.gcTime).toBe(30 * 60 * 1000);
    expect(queries?.staleTime).toBe(30 * 1000);
  });
});
