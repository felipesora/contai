import { useQuery } from '@tanstack/react-query';
import { buscarHealth } from '@/api/health';

export function useHealth() {
  return useQuery({ queryKey: ['health'], queryFn: buscarHealth });
}
