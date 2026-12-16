import { ehNegativo, type ValorApi } from '@/lib/dinheiro';
import { formatarMoeda } from '@/lib/formatadores';

/** Valor em BRL, vermelho quando negativo. */
export function Valor({ valor, className = '' }: { valor: ValorApi; className?: string }) {
  return (
    <span className={`tabular-nums ${ehNegativo(valor) ? 'text-erro' : ''} ${className}`}>
      {formatarMoeda(valor)}
    </span>
  );
}
