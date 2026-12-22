import type { TipoConta } from '@/api/contas';
import { BlocoDeIcone } from '@/components/ui/BlocoDeIcone';

const BANCO = 'M3 9l9-5 9 5zM5 9v9M10 9v9M14 9v9M19 9v9M3 20h18';

const ICONES: Record<TipoConta, { d: string; cor: string }> = {
  CORRENTE: { d: BANCO, cor: 'bg-cat-moradia' },
  POUPANCA: { d: 'M5 9h14v11H5zM8 9V7a4 4 0 0 1 8 0v2M12 13v3', cor: 'bg-cat-lazer' },
  DINHEIRO: { d: 'M3 7h18v10H3zM12 14a2 2 0 1 0 0-4 2 2 0 0 0 0 4', cor: 'bg-cat-mercado' },
  INVESTIMENTO: { d: 'M4 17l5-5 4 3 7-8M15 7h5v5', cor: 'bg-cat-rendimentos' },
};

export function IconeDaConta({ tipo }: { tipo: TipoConta }) {
  return <BlocoDeIcone {...ICONES[tipo]} />;
}
