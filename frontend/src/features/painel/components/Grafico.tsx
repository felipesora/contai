import type { CSSProperties, ReactNode } from 'react';
import { FUNDO_DA_SERIE, type Serie } from '@/features/painel/lib/graficos';

/**
 * Além da cor, cada série tem uma forma: verde e laranja se confundem para muita gente. O anel, da cor do card, separa o
 * marcador da linha e dos marcadores vizinhos.
 */
const FORMA_DA_SERIE: Record<Serie, string> = {
  receitas: 'rounded-full',
  despesas: 'rounded-[1px]',
  investimentos: 'rotate-45 rounded-[1px] scale-90',
};

type PropsMarcador = { serie: Serie; className?: string; style?: CSSProperties };

export function Marcador({ serie, className = '', style }: PropsMarcador) {
  return (
    <span
      aria-hidden="true"
      style={style}
      className={`inline-block size-2.5 shrink-0 ring-2 ring-superficie ${FUNDO_DA_SERIE[serie]} ${FORMA_DA_SERIE[serie]} ${className}`}
    />
  );
}

type Props = { id: string; titulo: string; nota: string; acao?: ReactNode; children: ReactNode };

/** Moldura dos gráficos: título e, logo abaixo, de onde vêm os números. */
export function Grafico({ id, titulo, nota, acao, children }: Props) {
  return (
    <section
      aria-labelledby={id}
      className="min-w-0 space-y-4 rounded-2xl border border-borda bg-superficie p-4"
    >
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div>
          <h2 id={id} className="text-lg font-semibold">
            {titulo}
          </h2>
          <p className="text-sm text-texto-suave">{nota}</p>
        </div>
        {acao}
      </div>
      {children}
    </section>
  );
}
