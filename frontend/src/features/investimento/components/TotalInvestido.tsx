import type { ReactNode } from 'react';
import { Valor } from '@/components/ui/Valor';
import type { TotalInvestido as Total } from '@/features/investimento/api/investimentos';
import { Rendimento } from '@/features/investimento/components/Rendimento';
import { paraCentavos } from '@/lib/dinheiro';

/**
 * O bloco petróleo, igual nos dois temas. O verde e o vermelho comuns não têm contraste nele: a troca é na variável,
 * para o `Valor` e o `Rendimento` seguirem decidindo a cor.
 */
export function TotalInvestido({ total }: { total: Total }) {
  return (
    <section
      aria-label="Total investido"
      className="rounded-card bg-petroleo p-5 text-white shadow-(--sombra-card) [--color-erro:var(--color-erro-no-petroleo)] [--color-sucesso:var(--color-sucesso-no-petroleo)] sm:p-6"
    >
      <dl className="flex flex-wrap items-end gap-x-12 gap-y-5">
        <div className="w-full min-w-0 md:w-auto">
          <dt className="text-sm font-medium text-marca-clara">Total investido</dt>
          <dd className="text-4xl leading-tight font-bold tracking-tight break-words">
            <Valor valor={total.valorAtual} />
          </dd>
        </div>
        <Numero rotulo="Aplicado">
          <Valor valor={total.aplicado} />
        </Numero>
        {paraCentavos(total.resgatado) > 0n && (
          <Numero rotulo="Resgatado">
            <Valor valor={total.resgatado} />
          </Numero>
        )}
        <Numero rotulo="Rendimento">
          <Rendimento {...total} semValor="Atualize um produto para ver" />
        </Numero>
      </dl>
    </section>
  );
}

function Numero({ rotulo, children }: { rotulo: string; children: ReactNode }) {
  return (
    <div className="min-w-0">
      <dt className="text-sm text-marca-clara">{rotulo}</dt>
      <dd className="text-lg font-semibold break-words">{children}</dd>
    </div>
  );
}
