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

  it('recarrega a lista e o detalhe dos investimentos: uma transferência muda o produto', async () => {
    const queryClient = new QueryClient();
    const detalhe = [...CHAVES.investimentos, 'p-1'];
    queryClient.setQueryData(CHAVES.investimentos, {});
    queryClient.setQueryData(detalhe, {});

    await invalidarDependentesDeLancamentos(queryClient);

    expect(queryClient.getQueryState(CHAVES.investimentos)?.isInvalidated).toBe(true);
    expect(queryClient.getQueryState(detalhe)?.isInvalidated).toBe(true);
  });

  it('recarrega as compras parceladas do cartão, ao pagar uma fatura ou excluir o pagamento', async () => {
    const queryClient = new QueryClient();
    const chave = [...CHAVES.cartoes, 'k-1', 'parceladas'];
    queryClient.setQueryData(chave, { totalRestante: '0.00', compras: [] });

    await invalidarDependentesDeLancamentos(queryClient);

    expect(queryClient.getQueryState(chave)?.isInvalidated).toBe(true);
  });
});
