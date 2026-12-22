import { useValoresOcultos } from '@/hooks/useValoresOcultos';
import { ehNegativo, paraCentavos, type ValorApi } from '@/lib/dinheiro';
import { formatarMoeda, MOEDA_OCULTA } from '@/lib/formatadores';
import type { TomDoValor } from '@/lib/tomDoValor';

type Props = {
  valor: ValorApi;
  className?: string;
  /** Sem o vermelho do negativo, para valor negativo que não é dívida nem gasto (ex.: saldo inicial). */
  neutro?: boolean;
  /** Nas listas de lançamentos, a cor vem do tipo (ver tomDoTipo), e não do sinal. Serve também para gasto somado. */
  tom?: TomDoValor;
  /** "+" antes do valor positivo, nas listas de lançamentos: o negativo já vem com "-". */
  comSinal?: boolean;
};

const COR_DO_TOM: Record<TomDoValor, string> = {
  receita: 'text-sucesso',
  despesa: 'text-erro',
  neutro: '',
};

/**
 * Valor em BRL. O negativo fica vermelho quando é despesa (`tom`) ou saldo negativo (sem `tom` nem `neutro`). Onde só há
 * gastos, como na fatura, o vermelho não separaria nada: use `neutro`.
 */
export function Valor({ valor, className = '', neutro = false, tom, comSinal = false }: Props) {
  const ocultos = useValoresOcultos();
  if (ocultos) {
    // Sem o sinal e sem o vermelho do saldo negativo, que também contam como a pessoa está
    return (
      <span className={`${tom ? COR_DO_TOM[tom] : ''} ${className}`}>
        <span aria-hidden="true">{MOEDA_OCULTA}</span>
        <span className="sr-only">Valor oculto</span>
      </span>
    );
  }

  // O total de despesas zerado não é gasto. Só aqui, e não com os valores ocultos: lá, a falta da cor contaria que é zero
  const semGasto = tom === 'despesa' && !ehNegativo(valor);
  const corDoTom = tom && !semGasto ? COR_DO_TOM[tom] : '';
  const saldoNegativo = !tom && !neutro && ehNegativo(valor);
  const cor = saldoNegativo ? 'text-erro' : corDoTom;
  const mais = comSinal && paraCentavos(valor) > 0n ? '+' : '';
  return (
    <span className={`tabular-nums ${cor} ${className}`}>{`${mais}${formatarMoeda(valor)}`}</span>
  );
}
