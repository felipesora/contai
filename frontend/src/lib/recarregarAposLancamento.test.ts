import { QueryClient } from '@tanstack/react-query';
import { CHAVES } from '@/lib/chavesConsulta';
import { invalidarDependentesDeLancamentos } from './recarregarAposLancamento';

describe('invalidarDependentesDeLancamentos', () => {
  it('recarrega os previstos de qualquer mês, para o previsto voltar quando o lançamento é excluído', async () => {
    const queryClient = new QueryClient();
    queryClient.setQueryData(CHAVES.previstos('2027-01'), { atrasados: [], doMes: [] });
    queryClient.setQueryData(CHAVES.previstos('2027-02'), { atrasados: [], doMes: [] });
    queryClient.setQueryData(CHAVES.recorrencias, []);
    queryClient.setQueryData(CHAVES.contas, []);

    await invalidarDependentesDeLancamentos(queryClient);

    for (const chave of [
      CHAVES.previstos('2027-01'),
      CHAVES.previstos('2027-02'),
      CHAVES.recorrencias,
      CHAVES.contas,
    ]) {
      expect(queryClient.getQueryState(chave)?.isInvalidated).toBe(true);
    }
  });
});
