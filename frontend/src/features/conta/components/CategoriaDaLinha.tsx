import type { Categoria } from '@/api/categorias';
import { EtiquetaCategoria } from '@/components/form/EtiquetaCategoria';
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

/** O id fica na etiqueta, que é para onde a tela Lançamentos leva o foco quando a linha some com o filtro. */
export function CategoriaDaLinha({ item, titulo, categorias, aoEscolher, aoTerminar }: Props) {
  const trocar = useTrocarCategoria(item.id);
  return (
    <EtiquetaCategoria
      id={idDoCampoDeCategoria(item.id)}
      titulo={titulo}
      tipo={item.tipo === 'RECEITA' ? 'RECEITA' : 'DESPESA'}
      atual={item.categoria}
      categorias={categorias}
      trocar={trocar}
      aoEscolher={aoEscolher}
      aoTerminar={aoTerminar}
    />
  );
}
