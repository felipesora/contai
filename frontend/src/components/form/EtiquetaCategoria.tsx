import { useEffect, useRef, useState, type ComponentProps } from 'react';
import { SeletorCategoria } from '@/components/form/SeletorCategoria';
import { mensagemErro } from '@/lib/errosApi';

type Props = Pick<
  ComponentProps<typeof SeletorCategoria>,
  'id' | 'titulo' | 'tipo' | 'atual' | 'categorias' | 'trocar' | 'aoEscolher' | 'aoTerminar'
>;

/**
 * A categoria aparece como etiqueta e vira seletor só ao clicar: um select em cada linha poluía a lista, ainda mais no
 * celular. Escolher já salva, e a etiqueta volta com o foco. Serve a Lançamentos e ao detalhe da fatura: cada tela
 * passa a sua mutação em `trocar`.
 */
export function EtiquetaCategoria({
  id,
  titulo,
  tipo,
  atual,
  categorias,
  trocar,
  aoEscolher,
  aoTerminar,
}: Props) {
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
        id={id}
        titulo={titulo}
        tipo={tipo}
        atual={atual}
        categorias={categorias}
        trocar={trocar}
        autoFocus
        aoSair={fechar}
        aoEscolher={() => {
          aoEscolher?.();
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
        id={id}
        type="button"
        aria-label={`Categoria de ${titulo}: ${atual?.nome ?? 'Sem categoria'}. Trocar`}
        // aria-disabled, e não disabled: o foco volta para a etiqueta logo depois de escolher, enquanto ainda salva
        aria-disabled={trocar.isPending}
        onClick={() => !trocar.isPending && setEditando(true)}
        // O before leva o toque a 44px sem engordar a etiqueta; sobra mais em cima, onde só há texto
        className="relative inline-flex items-center gap-1 rounded-full before:absolute before:inset-x-0 before:-top-4 before:-bottom-1 bg-fundo px-2.5 py-0.5 text-sm text-texto-suave hover:bg-borda hover:text-texto aria-disabled:cursor-wait aria-disabled:opacity-70"
      >
        {trocar.isPending ? 'Salvando…' : (atual?.nome ?? 'Sem categoria')}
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
