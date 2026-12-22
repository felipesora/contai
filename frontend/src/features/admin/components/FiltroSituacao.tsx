import { FILTROS, type FiltroSituacao as Filtro } from '@/features/admin/lib/acoesUsuario';

type Props = { valor: Filtro; aoMudar: (valor: Filtro) => void };

export function FiltroSituacao({ valor, aoMudar }: Props) {
  return (
    <div role="group" aria-label="Filtrar por situação" className="flex flex-wrap gap-2">
      {FILTROS.map((filtro) => {
        const ativo = filtro.valor === valor;
        return (
          <button
            key={filtro.valor}
            type="button"
            aria-pressed={ativo}
            onClick={() => aoMudar(filtro.valor)}
            className={`min-h-11 rounded-full border px-4 text-sm font-semibold transition-colors ${
              ativo
                ? 'border-botao bg-botao text-white'
                : 'border-borda bg-superficie text-texto-suave hover:text-texto'
            }`}
          >
            {filtro.rotulo}
          </button>
        );
      })}
    </div>
  );
}
