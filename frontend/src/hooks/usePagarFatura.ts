import { useMutation, useQueryClient } from '@tanstack/react-query';
import { pagarFatura, type DadosPagar } from '@/api/cartoes';
import { CHAVES } from '@/lib/chavesConsulta';
import type { Mes } from '@/lib/mes';
import { invalidarDependentesDeLancamentos } from '@/lib/recarregarAposLancamento';

/**
 * O pagamento é um lançamento, e muda também o saldo e o extrato. Recusado, recarrega as faturas: o total pode ter
 * mudado, ou ela já ter sido paga em outra aba.
 */
export function usePagarFatura(cartaoId: string, mes: Mes) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (dados: DadosPagar) => pagarFatura(cartaoId, mes, dados),
    onSuccess: () => invalidarDependentesDeLancamentos(queryClient),
    onError: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: CHAVES.cartoes }),
        queryClient.invalidateQueries({ queryKey: CHAVES.painel }),
      ]),
  });
}
