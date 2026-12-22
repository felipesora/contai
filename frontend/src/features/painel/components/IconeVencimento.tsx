import { IconeCategoria } from '@/components/ui/IconeCategoria';
import { IconeCartoes } from '@/components/ui/Icones';
import type { Vencimento } from '@/features/painel/api/painel';

/** A fatura junta várias categorias, então leva o ícone de cartão; a recorrência, o da categoria dela. */
export function IconeVencimento({ vencimento }: { vencimento: Vencimento }) {
  if (vencimento.tipo !== 'FATURA') {
    return <IconeCategoria nome={vencimento.categoria?.nome ?? null} />;
  }
  return (
    <span
      aria-hidden="true"
      className="grid size-10 shrink-0 place-items-center rounded-xl bg-cat-cartao text-white"
    >
      <IconeCartoes />
    </span>
  );
}
