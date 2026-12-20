import type { Categoria } from '@/api/categorias';
import { SeletorCategoria } from '@/components/form/SeletorCategoria';
import type { LancamentoDoMes } from '@/features/conta/api/contas';
import { useTrocarCategoria } from '@/features/conta/hooks/useContasEscrita';
import { idDoCampoDeCategoria } from '@/features/conta/lib/regrasConta';

type Props = {
  /** Receita ou despesa de conta ativa. */
  item: LancamentoDoMes;
  titulo: string;
  categorias: Categoria[];
  aoEscolher: () => void;
  aoTerminar: () => void;
};

export function CategoriaDaLinha({ item, ...resto }: Props) {
  const trocar = useTrocarCategoria(item.id);
  return (
    <SeletorCategoria
      {...resto}
      id={idDoCampoDeCategoria(item.id)}
      tipo={item.tipo === 'RECEITA' ? 'RECEITA' : 'DESPESA'}
      atual={item.categoria}
      trocar={trocar}
    />
  );
}
