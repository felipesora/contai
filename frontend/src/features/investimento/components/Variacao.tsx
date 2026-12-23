import type { ReactNode } from 'react';
import { Rendimento } from '@/features/investimento/components/Rendimento';
import { useValoresOcultos } from '@/hooks/useValoresOcultos';
import { paraCentavos, type ValorApi } from '@/lib/dinheiro';

/** "+R$ 63,35 desde a informação anterior". Com os valores ocultos, nem o "Sem mudança" aparece. */
export function Variacao({ valor, children }: { valor: ValorApi; children: ReactNode }) {
  const ocultos = useValoresOcultos();
  if (!ocultos && paraCentavos(valor) === 0n) return 'Sem mudança';
  return (
    <>
      <Rendimento rendimento={valor} rendimentoPercentual={null} semValor="" /> {children}
    </>
  );
}
