import { useContext } from 'react';
import { MesContext } from './mesContext';

/** Mês selecionado no cabeçalho, compartilhado por todas as telas. */
export function useMes() {
  const ctx = useContext(MesContext);
  if (!ctx) throw new Error('useMes precisa estar dentro de <MesProvider>');
  return ctx;
}
