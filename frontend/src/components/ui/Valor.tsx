import { ehNegativo, type ValorApi } from '@/lib/dinheiro';
import { formatarMoeda } from '@/lib/formatadores';

type Props = {
  valor: ValorApi;
  className?: string;
  /** Sem o vermelho do negativo, para valor negativo que não é dívida nem gasto (ex.: saldo inicial). */
  neutro?: boolean;
};

/** Valor em BRL, vermelho quando negativo. */
export function Valor({ valor, className = '', neutro = false }: Props) {
  return (
    <span
      className={`tabular-nums ${!neutro && ehNegativo(valor) ? 'text-erro' : ''} ${className}`}
    >
      {formatarMoeda(valor)}
    </span>
  );
}
