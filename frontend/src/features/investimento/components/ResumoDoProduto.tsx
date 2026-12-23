import type { ReactNode } from 'react';
import { Card } from '@/components/ui/Card';
import { Valor } from '@/components/ui/Valor';
import type { Investimento } from '@/features/investimento/api/investimentos';
import {
  RendimentoDoProduto,
  ValorDoProduto,
} from '@/features/investimento/components/NumerosDoProduto';

/** Os números no detalhe, com a ação de atualizar o valor ao lado dele. */
export function ResumoDoProduto({ produto, acao }: { produto: Investimento; acao?: ReactNode }) {
  return (
    <Card como="section" aria-label="Resumo do produto" className="space-y-4 p-5">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div className="min-w-0">
          <p className="text-sm text-texto-suave">Valor atual</p>
          <ValorDoProduto produto={produto} />
        </div>
        {acao}
      </div>
      <dl className="grid gap-3 border-t border-borda pt-4 text-sm sm:grid-cols-3">
        <Numero rotulo="Aplicado">
          <Valor valor={produto.aplicado} />
        </Numero>
        <Numero rotulo="Resgatado">
          <Valor valor={produto.resgatado} />
        </Numero>
        <Numero rotulo="Rendimento">
          <RendimentoDoProduto produto={produto} />
        </Numero>
      </dl>
    </Card>
  );
}

function Numero({ rotulo, children }: { rotulo: string; children: ReactNode }) {
  return (
    <div className="flex min-w-0 flex-wrap justify-between gap-x-3 sm:block">
      <dt className="text-texto-suave">{rotulo}</dt>
      <dd className="font-semibold sm:text-base">{children}</dd>
    </div>
  );
}
