import type { ReactNode } from 'react';
import { Selo } from '@/components/ui/Selo';
import { Valor } from '@/components/ui/Valor';
import type { Investimento } from '@/features/investimento/api/investimentos';
import { Rendimento } from '@/features/investimento/components/Rendimento';
import { estaDesatualizado, quandoAtualizou } from '@/features/investimento/lib/textosInvestimento';
import { hojeEmSaoPaulo } from '@/lib/datas';
import { paraCentavos } from '@/lib/dinheiro';

/** Quanto vale, de quando é esse valor e de onde ele vem. No card da lista e no detalhe. */
export function NumerosDoProduto({ produto }: { produto: Investimento }) {
  const hoje = hojeEmSaoPaulo();
  return (
    <div className="space-y-4">
      <div>
        <p className="text-2xl font-bold tracking-tight break-words">
          <Valor valor={produto.valorAtual} />
        </p>
        <p className="flex flex-wrap items-center gap-x-2 gap-y-1 text-sm text-texto-suave">
          {quandoAtualizou(produto.atualizadoEm, hoje)}
          {estaDesatualizado(produto, hoje) && <Selo tom="alerta">Desatualizado</Selo>}
        </p>
      </div>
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
          <Rendimento
            {...produto}
            semValor={produto.arquivado ? 'Sem valor informado' : 'Atualize para ver'}
          />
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
