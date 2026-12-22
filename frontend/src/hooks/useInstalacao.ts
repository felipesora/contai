import { useSyncExternalStore } from 'react';
import { assinarInstalacao, formaDeInstalar } from '@/lib/instalacao';

export function useInstalacao() {
  return useSyncExternalStore(assinarInstalacao, formaDeInstalar);
}
