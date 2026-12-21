import { useEffect, useRef, useState } from 'react';
import type { Categoria } from '@/api/categorias';
import { SeletorCategoria } from '@/components/form/SeletorCategoria';
import type { LancamentoDoMes } from '@/features/conta/api/contas';
import { useTrocarCategoria } from '@/features/conta/hooks/useContasEscrita';
import { idDoCampoDeCategoria } from '@/features/conta/lib/regrasConta';
import { mensagemErro } from '@/lib/errosApi';

type Props = {
  /** Receita ou despesa de conta ativa. */
  item: LancamentoDoMes;
  titulo: string;
  categorias: Categoria[];
  aoEscolher: () => void;
  aoTerminar: () => void;
};

/**
 * A categoria aparece como etiqueta e vira seletor só ao clicar: um select em cada linha poluía a lista, ainda mais no
 * celular. Escolher já salva, e a etiqueta volta com o foco. O id fica na etiqueta, que é para onde a tela Lançamentos
 * leva o foco quando a linha some com o filtro.
 */
export function CategoriaDaLinha({ item, titulo, categorias, aoEscolher, aoTerminar }: Props) {
  const trocar = useTrocarCategoria(item.id);
  const [editando, setEditando] = useState(false);
  const etiqueta = useRef<HTMLButtonElement>(null);
  const focarEtiqueta = useRef(false);

  useEffect(() => {
    if (editando || !focarEtiqueta.current) return;
    focarEtiqueta.current = false;
    etiqueta.current?.focus();
  }, [editando]);

  const fechar = () => {
    focarEtiqueta.current = true;
    setEditando(false);
  };

  if (editando) {
    return (
      <SeletorCategoria
        id={idDoCampoDeCategoria(item.id)}
        titulo={titulo}
        tipo={item.tipo === 'RECEITA' ? 'RECEITA' : 'DESPESA'}
        atual={item.categoria}
        categorias={categorias}
        trocar={trocar}
        autoFocus
        aoSair={fechar}
        aoEscolher={() => {
          aoEscolher();
          fechar();
        }}
        aoTerminar={aoTerminar}
      />
    );
  }

  return (
    <div className="mt-1 space-y-1">
      <button
        ref={etiqueta}
        id={idDoCampoDeCategoria(item.id)}
        type="button"
        aria-label={`Categoria de ${titulo}: ${item.categoria?.nome ?? 'Sem categoria'}. Trocar`}
        // aria-disabled, e não disabled: o foco volta para a etiqueta logo depois de escolher, enquanto ainda salva
        aria-disabled={trocar.isPending}
        onClick={() => !trocar.isPending && setEditando(true)}
        className="inline-flex items-center gap-1 rounded-full bg-fundo px-2.5 py-0.5 text-sm text-texto-suave hover:bg-borda hover:text-texto aria-disabled:cursor-wait aria-disabled:opacity-70"
      >
        {trocar.isPending ? 'Salvando…' : (item.categoria?.nome ?? 'Sem categoria')}
        <span aria-hidden="true">▾</span>
      </button>
      {trocar.error && (
        <p role="alert" className="text-sm text-erro">
          Não foi possível trocar a categoria: {mensagemErro(trocar.error)}
        </p>
      )}
    </div>
  );
}
