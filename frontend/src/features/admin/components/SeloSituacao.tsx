import { Selo, type TomDoSelo } from '@/components/ui/Selo';
import type { Situacao } from '@/features/auth/api/auth';

const SELOS: Record<Situacao, { rotulo: string; tom: TomDoSelo }> = {
  PENDENTE: { rotulo: 'Pendente', tom: 'alerta' },
  APROVADO: { rotulo: 'Aprovado', tom: 'sucesso' },
  RECUSADO: { rotulo: 'Recusado', tom: 'neutro' },
  BLOQUEADO: { rotulo: 'Bloqueado', tom: 'erro' },
};

export function SeloSituacao({ situacao }: { situacao: Situacao }) {
  const { rotulo, tom } = SELOS[situacao];
  return <Selo tom={tom}>{rotulo}</Selo>;
}
