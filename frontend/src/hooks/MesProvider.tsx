import { useState, type ReactNode } from 'react';
import { mesAtual, type Mes } from '@/lib/mes';
import { MesContext } from './mesContext';

/** Guarda o mês selecionado no cabeçalho para todas as telas. */
export function MesProvider({ children }: { children: ReactNode }) {
  const [mes, setMes] = useState<Mes>(() => mesAtual());
  return <MesContext.Provider value={{ mes, setMes }}>{children}</MesContext.Provider>;
}
