import { textoDasRecorrencias, textoDoTotal } from '@/features/cartao/lib/textosCartao';
import { useFaturasPrevistas } from '@/hooks/useFaturasPrevistas';
import type { Mes } from '@/lib/mes';

/**
 * Quanto a fatura atual deve dar até fechar. É um complemento: carregando, com erro ou sem recorrência pendente, não
 * mostra nada, e a tela fica como seria sem ela. A API só prevê a fatura atual, então outro mês também não mostra.
 */
export function PrevisaoDaFatura({ cartaoId, mes }: { cartaoId: string; mes: Mes }) {
  const previstas = useFaturasPrevistas();
  if (!previstas.isSuccess) return null;
  const prevista = previstas.data.find((f) => f.cartaoId === cartaoId && f.mesReferencia === mes);
  if (!prevista || prevista.quantidadeDeRecorrencias === 0) return null;

  return (
    <div className="space-y-1 text-sm text-texto-suave">
      <p>
        Prevista até fechar:{' '}
        <strong className="font-semibold text-texto tabular-nums">
          {textoDoTotal(prevista.totalPrevisto)}
        </strong>
      </p>
      <p>{textoDasRecorrencias(prevista)}</p>
      <p>Compras já lançadas + recorrências pendentes. Compras novas não entram.</p>
    </div>
  );
}
