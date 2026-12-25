import { useCallback, useState } from 'react';
import type { Vencimento } from '@/features/painel/api/painel';
import { ehContaAPagar } from '@/features/painel/lib/carteira';
import { marcarBoasVindas, viuBoasVindas } from '@/features/painel/lib/memoriaDaCarteira';
import { hojeEmSaoPaulo } from '@/lib/datas';

/** O que a carteira lembra. Tudo dura até a pessoa sair do painel; só a primeira vez fica salva no navegador. */
export function useCarteira(usuarioId: string) {
  const hoje = hojeEmSaoPaulo();
  // O dia, e não só um "sim": com o painel aberto de um dia para o outro, a carteira volta
  const [fechadaEm, setFechadaEm] = useState<string | null>(null);
  const [primeiraVez] = useState(() => !viuBoasVindas(usuarioId));
  const [recemPago, setRecemPago] = useState<Vencimento | null>(null);

  /** Na próxima vez que a pessoa abrir o painel, as boas-vindas não aparecem mais. */
  const mostrouBoasVindas = useCallback(() => marcarBoasVindas(usuarioId), [usuarioId]);

  const fechada = fechadaEm === hoje;

  return {
    hoje,
    primeiraVez,
    recemPago,
    fechada,
    fechar: () => {
      setFechadaEm(hoje);
      setRecemPago(null);
    },
    pagouPelaCarteira: setRecemPago,
    /** Pagar pela lista não reabre a carteira fechada: o aviso já confirma o pagamento. */
    pagouPelaLista: (vencimento: Vencimento) => {
      if (!fechada && ehContaAPagar(vencimento)) setRecemPago(vencimento);
    },
    mostrouBoasVindas,
  };
}

export type EstadoDaCarteira = ReturnType<typeof useCarteira>;
