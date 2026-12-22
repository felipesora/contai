import { useLayoutEffect, useSyncExternalStore } from 'react';
import {
  aplicarTema,
  assinarTema,
  escolherTema,
  temaEscolhido,
  temaVisivel as lerTemaVisivel,
} from '@/lib/tema';

/** `tema` é a escolha (claro, escuro, sistema ou horário); `temaVisivel` é o que está na tela (claro ou escuro). */
export function useTema() {
  const tema = useSyncExternalStore(assinarTema, temaEscolhido);
  const temaVisivel = useSyncExternalStore(assinarTema, lerTemaVisivel);
  return { tema, temaVisivel, escolherTema };
}

/** Mantém a página no tema atual. Usado uma vez, no App. */
export function useAplicarTema() {
  const { temaVisivel } = useTema();
  useLayoutEffect(() => aplicarTema(temaVisivel), [temaVisivel]);
}
