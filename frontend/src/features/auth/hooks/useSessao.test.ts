import { QueryClient } from '@tanstack/react-query';
import { CHAVE_SESSAO, encerrarSessaoNoCache } from './useSessao';

describe('encerrarSessaoNoCache', () => {
  it('marca a sessão como null e apaga os dados do usuário anterior', () => {
    const queryClient = new QueryClient();
    queryClient.setQueryData(CHAVE_SESSAO, { id: '1' });
    queryClient.setQueryData(['contas'], [{ id: 'c1' }]);

    encerrarSessaoNoCache(queryClient);

    expect(queryClient.getQueryData(CHAVE_SESSAO)).toBeNull();
    expect(queryClient.getQueryData(['contas'])).toBeUndefined();
  });
});
