import { IconeAnterior, IconeProximo } from '@/components/ui/Icones';
import { useMes } from '@/hooks/useMes';
import { formatarMes, somarMeses } from '@/lib/mes';

export function SeletorMes() {
  const { mes, setMes } = useMes();
  const botao =
    'grid size-11 place-items-center rounded-xl text-texto-suave hover:bg-fundo hover:text-texto';

  return (
    <div className="flex items-center rounded-xl border border-borda bg-superficie">
      <button
        type="button"
        className={botao}
        onClick={() => setMes(somarMeses(mes, -1))}
        aria-label="Mês anterior"
      >
        <IconeAnterior />
      </button>
      {/* inline-block: o first-letter não vale em elemento inline */}
      <span
        className="inline-block min-w-36 text-center text-sm font-semibold first-letter:uppercase"
        aria-live="polite"
      >
        {formatarMes(mes)}
      </span>
      <button
        type="button"
        className={botao}
        onClick={() => setMes(somarMeses(mes, 1))}
        aria-label="Próximo mês"
      >
        <IconeProximo />
      </button>
    </div>
  );
}
