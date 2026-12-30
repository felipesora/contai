import type { ReactNode } from 'react';
import { Card } from '@/components/ui/Card';
import { Valor } from '@/components/ui/Valor';
import type { RespostaDaCompra } from '@/features/painel/api/possoComprar';
import { nomeDoMesDe } from '@/lib/mes';

/** Os números que a API usou: é onde a pessoa percebe se falta cadastrar algo. */
export function OQueConsiderei({ considerado }: Pick<RespostaDaCompra, 'considerado'>) {
  return (
    <Card
      como="section"
      aria-labelledby="titulo-considerado"
      className="min-w-0 space-y-2 p-4 sm:p-5"
    >
      <h2 id="titulo-considerado" className="text-lg font-bold">
        O que eu considerei
      </h2>
      <dl className="divide-y divide-borda text-sm">
        <Linha rotulo="Saldo hoje, sem investimentos">
          <Valor valor={considerado.saldoAtual} />
        </Linha>
        <Linha rotulo="Renda por mês">
          <Valor valor={considerado.rendaMensal} />
        </Linha>
        <Linha rotulo="Contas fixas por mês">
          <Valor valor={considerado.despesasFixasMensais} />
        </Linha>
        {considerado.parcelasExistentes && (
          <Linha
            rotulo={`Parcelas que você já tem em ${nomeDoMesDe(considerado.parcelasExistentes.mes)}`}
          >
            <Valor valor={considerado.parcelasExistentes.valor} />
          </Linha>
        )}
        {considerado.limiteDisponivel !== null && (
          <Linha rotulo="Limite livre no cartão">
            <Valor valor={considerado.limiteDisponivel} />
          </Linha>
        )}
        {considerado.gastoDoDiaADiaMensal === null ? (
          <Linha rotulo="Gastos do dia a dia por mês">Ainda não sei</Linha>
        ) : (
          <Linha
            rotulo="Gastos do dia a dia por mês"
            nota={`média dos últimos ${considerado.diasConsiderados} dias`}
          >
            <Valor valor={considerado.gastoDoDiaADiaMensal} />
          </Linha>
        )}
      </dl>
    </Card>
  );
}

function Linha({ rotulo, nota, children }: { rotulo: string; nota?: string; children: ReactNode }) {
  return (
    <div className="flex justify-between gap-4 py-2">
      <dt className="text-texto-suave">
        {rotulo}
        {nota && <span className="block">{nota}</span>}
      </dt>
      <dd className="text-right font-semibold">{children}</dd>
    </div>
  );
}
