import type { ReactNode } from 'react';
import { Selo } from '@/components/ui/Selo';
import { Valor } from '@/components/ui/Valor';
import type { Investimento } from '@/features/investimento/api/investimentos';
import { Rendimento } from '@/features/investimento/components/Rendimento';
import { estaDesatualizado, quandoAtualizou } from '@/features/investimento/lib/textosInvestimento';
import { hojeEmSaoPaulo } from '@/lib/datas';
import { paraCentavos } from '@/lib/dinheiro';

/** Quanto vale e de quando é esse valor. */
export function ValorDoProduto({ produto }: { produto: Investimento }) {
  const hoje = hojeEmSaoPaulo();
  return (
    <div className="min-w-0">
      <p className="text-2xl font-bold tracking-tight break-words">
        <Valor valor={produto.valorAtual} />
      </p>
      <p className="flex flex-wrap items-center gap-x-2 gap-y-1 text-sm text-texto-suave">
        {quandoAtualizou(produto.atualizadoEm, hoje)}
        {estaDesatualizado(produto, hoje) && <Selo tom="alerta">Desatualizado</Selo>}
      </p>
    </div>
  );
}

export function RendimentoDoProduto({ produto }: { produto: Investimento }) {
  return (
    <Rendimento
      {...produto}
      semValor={produto.arquivado ? 'Sem valor informado' : 'Atualize para ver'}
    />
  );
}

/** Os números no card da lista. */
export function NumerosDoProduto({ produto }: { produto: Investimento }) {
  return (
    <div className="space-y-4">
      <ValorDoProduto produto={produto} />
      <dl className="space-y-1.5 border-t border-borda pt-3 text-sm">
        <Linha rotulo="Aplicado">
          <Valor valor={produto.aplicado} />
        </Linha>
        {paraCentavos(produto.resgatado) > 0n && (
          <Linha rotulo="Resgatado">
            <Valor valor={produto.resgatado} />
          </Linha>
        )}
        <Linha rotulo="Rendimento">
          <RendimentoDoProduto produto={produto} />
        </Linha>
      </dl>
    </div>
  );
}

function Linha({ rotulo, children }: { rotulo: string; children: ReactNode }) {
  return (
    <div className="flex flex-wrap justify-between gap-x-3">
      <dt className="text-texto-suave">{rotulo}</dt>
      <dd className="font-semibold">{children}</dd>
    </div>
  );
}
