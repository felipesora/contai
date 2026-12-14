import type { Situacao } from '@/features/auth/api/auth';

const SELOS: Record<Situacao, { rotulo: string; estilo: string }> = {
  PENDENTE: { rotulo: 'Pendente', estilo: 'bg-alerta-fundo text-alerta' },
  APROVADO: { rotulo: 'Aprovado', estilo: 'bg-sucesso-fundo text-sucesso' },
  RECUSADO: { rotulo: 'Recusado', estilo: 'bg-fundo text-texto-suave' },
  BLOQUEADO: { rotulo: 'Bloqueado', estilo: 'bg-erro-fundo text-erro' },
};

// A situação vai escrita, não só na cor (WCAG 1.4.1).
export function SeloSituacao({ situacao }: { situacao: Situacao }) {
  const { rotulo, estilo } = SELOS[situacao];
  return (
    <span className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${estilo}`}>{rotulo}</span>
  );
}
