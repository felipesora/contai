import { useCallback, useState } from 'react';
import type { Vencimento } from '@/features/painel/api/painel';
import {
  ehContaAPagar,
  ehMaisUrgente,
  type SituacaoDaCarteira,
} from '@/features/painel/lib/carteira';
import {
  lerFechamento,
  marcarBoasVindas,
  salvarFechamento,
  viuBoasVindas,
} from '@/features/painel/lib/memoriaDaCarteira';
import { hojeEmSaoPaulo } from '@/lib/datas';

/**
 * O que a carteira lembra. A conta recém-paga e a primeira vez duram até a pessoa sair do painel; o fechamento, até o
 * fim do dia.
 */
export function useCarteira(usuarioId: string) {
  const hoje = hojeEmSaoPaulo();
  const [fechamento, setFechamento] = useState(() => lerFechamento(usuarioId));
  const [primeiraVez] = useState(() => !viuBoasVindas(usuarioId));
  const [recemPago, setRecemPago] = useState<Vencimento | null>(null);

  /** Na próxima vez que a pessoa abrir o painel, as boas-vindas não aparecem mais. */
  const mostrouBoasVindas = useCallback(() => marcarBoasVindas(usuarioId), [usuarioId]);

  const fechadaEm = fechamento?.dia === hoje ? fechamento.situacao : null;

  return {
    hoje,
    primeiraVez,
    recemPago,
    fechadaHoje: fechadaEm !== null,
    /** Fechada, só volta no mesmo dia por algo mais urgente. */
    visivel: (situacao: SituacaoDaCarteira) =>
      recemPago !== null || fechadaEm === null || ehMaisUrgente(situacao, fechadaEm),
    fechar: (situacao: SituacaoDaCarteira) => {
      const novo = { dia: hoje, situacao };
      salvarFechamento(usuarioId, novo);
      setFechamento(novo);
      setRecemPago(null);
    },
    pagouPelaCarteira: setRecemPago,
    /** Pagar pela lista não reabre a carteira fechada: o aviso já confirma o pagamento. */
    pagouPelaLista: (vencimento: Vencimento) => {
      if (!ehContaAPagar(vencimento)) return;
      if (fechadaEm === null || recemPago !== null) setRecemPago(vencimento);
    },
    mostrouBoasVindas,
  };
}

export type EstadoDaCarteira = ReturnType<typeof useCarteira>;
