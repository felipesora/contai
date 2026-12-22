import { useEffect, useRef, useState } from 'react';

/**
 * O item que a pessoa pediu para excluir e o foco depois disso. O diálogo devolve o foco para o botão que o abriu, mas
 * o botão some junto com a linha: sem isto, quem usa teclado ou leitor de tela voltaria para o começo da página.
 */
export function useExcluirDaLista<T>() {
  const [aExcluir, setAExcluir] = useState<T | null>(null);
  const tituloDaLista = useRef<HTMLHeadingElement>(null);
  const excluiu = useRef(false);

  // Espera o diálogo fechar: enquanto ele está aberto, o resto da página não recebe foco
  useEffect(() => {
    if (aExcluir !== null || !excluiu.current) return;
    excluiu.current = false;
    tituloDaLista.current?.focus();
  }, [aExcluir]);

  return {
    aExcluir,
    pedirParaExcluir: setAExcluir,
    fechar: () => setAExcluir(null),
    aoExcluir: () => {
      excluiu.current = true;
      setAExcluir(null);
    },
    /** Vai no título da lista, com `tabIndex={-1}`. */
    tituloDaLista,
  };
}
