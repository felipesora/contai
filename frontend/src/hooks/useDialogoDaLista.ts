import { useEffect, useRef, useState } from 'react';

/**
 * O diálogo aberto a partir de um item da lista e o foco depois dele. Ao fechar, o foco volta para o botão que abriu o
 * diálogo, mas excluir, arquivar ou pagar tira esse botão da tela: sem isto, quem usa teclado ou leitor de tela
 * voltaria para o começo da página.
 */
export function useDialogoDaLista<T>() {
  const [dialogo, setDialogo] = useState<T | null>(null);
  const tituloDaLista = useRef<HTMLHeadingElement>(null);
  const concluiu = useRef(false);

  // Espera o diálogo fechar: enquanto ele está aberto, o resto da página não recebe foco
  useEffect(() => {
    if (dialogo !== null || !concluiu.current) return;
    concluiu.current = false;
    tituloDaLista.current?.focus();
  }, [dialogo]);

  return {
    dialogo,
    abrir: setDialogo,
    /** Desistiu, ou o botão que abriu continua na tela. */
    fechar: () => setDialogo(null),
    /** A ação deu certo e tirou o botão da tela. */
    concluir: () => {
      concluiu.current = true;
      setDialogo(null);
    },
    /** Vai no título da lista, com `tabIndex={-1}`. */
    tituloDaLista,
  };
}
