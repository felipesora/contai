import type { ReactNode } from 'react';
import { Card } from '@/components/ui/Card';

type Props = { id: string; titulo: string; nota: string; acao?: ReactNode; children: ReactNode };

/** Moldura dos blocos do painel: título e, logo abaixo, de onde vêm os números. */
export function Bloco({ id, titulo, nota, acao, children }: Props) {
  return (
    <Card como="section" aria-labelledby={id} className="min-w-0 space-y-4 p-4 sm:p-5">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div>
          <h2 id={id} className="text-lg font-bold">
            {titulo}
          </h2>
          <p className="text-sm text-texto-suave">{nota}</p>
        </div>
        {acao}
      </div>
      {children}
    </Card>
  );
}
