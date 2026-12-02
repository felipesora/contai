import { createContext } from 'react';
import type { Mes } from '@/lib/mes';

export type MesContextValue = { mes: Mes; setMes: (mes: Mes) => void };

export const MesContext = createContext<MesContextValue | null>(null);
