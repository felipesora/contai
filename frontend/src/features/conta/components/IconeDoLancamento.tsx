import { IconeCategoria } from '@/components/ui/IconeCategoria';
import { IconeDeTraco } from '@/components/ui/Icones';
import type { TipoLancamento } from '@/features/conta/api/contas';

type SemCategoria = Exclude<TipoLancamento, 'RECEITA' | 'DESPESA'> | 'INVESTIMENTO';

const ICONES: Record<SemCategoria, { d: string; cor: string }> = {
  TRANSFERENCIA: { d: 'M4 8h15M15 4l4 4-4 4M20 16H5M9 12l-4 4 4 4', cor: 'bg-cat-neutra' },
  INVESTIMENTO: { d: 'M4 20h16M7 16v-4M12 16V8M17 16V4', cor: 'bg-cat-rendimentos' },
  PAGAMENTO_FATURA: { d: 'M3 6h18v12H3zM3 10h18M7 14.5h3', cor: 'bg-cat-neutra' },
  SALDO_INICIAL: { d: 'M6 21V4M6 5h12l-3 4 3 4H6', cor: 'bg-cat-neutra' },
};

type Props = { tipo: TipoLancamento; investimento?: boolean; categoria: { nome: string } | null };

/** Só enfeite, como o IconeCategoria. O que não tem categoria (transferência, fatura paga) ganha o ícone do tipo. */
export function IconeDoLancamento({ tipo, investimento = false, categoria }: Props) {
  if (tipo === 'RECEITA' || tipo === 'DESPESA') {
    return <IconeCategoria nome={categoria?.nome ?? null} />;
  }
  const { d, cor } = ICONES[investimento ? 'INVESTIMENTO' : tipo];
  return (
    <span
      aria-hidden="true"
      className={`grid size-10 shrink-0 place-items-center rounded-xl text-white ${cor}`}
    >
      <IconeDeTraco d={d} />
    </span>
  );
}
