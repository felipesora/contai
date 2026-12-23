import { useLayoutEffect, useSyncExternalStore } from 'react';
import {
  aplicarTema,
  assinarTema,
  escolherTema,
  telaSempreClara,
  temaEscolhido,
  temaVisivel as lerTemaVisivel,
} from '@/lib/tema';

/** `tema` é a escolha (claro, escuro, sistema ou horário); `temaVisivel` é o que está na tela (claro ou escuro). */
export function useTema() {
  const tema = useSyncExternalStore(assinarTema, temaEscolhido);
  const temaVisivel = useSyncExternalStore(assinarTema, lerTemaVisivel);
  return { tema, temaVisivel, escolherTema };
}

/** Mantém a página no tema atual, menos nas telas sempre claras. Usado uma vez, no App. */
export function useAplicarTema(caminho: string) {
  const { temaVisivel } = useTema();
  const tema = telaSempreClara(caminho) ? 'claro' : temaVisivel;
  useLayoutEffect(() => aplicarTema(tema), [tema]);
}
