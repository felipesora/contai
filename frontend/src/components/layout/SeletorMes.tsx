import { useMes } from '@/hooks/useMes';
import { formatarMes, somarMeses } from '@/lib/mes';

export function SeletorMes() {
  const { mes, setMes } = useMes();
  const botao = 'rounded-md px-2 py-1 text-slate-600 hover:bg-slate-100';

  return (
    <div className="flex items-center gap-1">
      <button
        type="button"
        className={botao}
        onClick={() => setMes(somarMeses(mes, -1))}
        aria-label="Mês anterior"
      >
        ‹
      </button>
      <span className="min-w-36 text-center text-sm font-medium capitalize" aria-live="polite">
        {formatarMes(mes)}
      </span>
      <button
        type="button"
        className={botao}
        onClick={() => setMes(somarMeses(mes, 1))}
        aria-label="Próximo mês"
      >
        ›
      </button>
    </div>
  );
}
