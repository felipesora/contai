import { createContext } from 'react';

/** Sem o provider não faz nada: um componente testado sozinho não precisa dele. */
export const AvisoContext = createContext<(texto: string) => void>(() => {});
