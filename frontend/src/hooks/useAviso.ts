import { useContext } from 'react';
import { AvisoContext } from './avisoContext';

/** Mostra uma mensagem curta de sucesso, que some sozinha. Erro não vai aqui: ele precisa ficar na tela. */
export function useAviso() {
  return useContext(AvisoContext);
}
