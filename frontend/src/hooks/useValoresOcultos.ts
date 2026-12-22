import { useSyncExternalStore } from 'react';
import { assinarValoresOcultos, valoresOcultos } from '@/lib/valoresOcultos';

export function useValoresOcultos() {
  return useSyncExternalStore(assinarValoresOcultos, valoresOcultos);
}
