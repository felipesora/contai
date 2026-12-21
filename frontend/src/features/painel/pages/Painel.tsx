import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { BarrasDoMes } from '@/features/painel/components/BarrasDoMes';
import { CardsDeSaldo } from '@/features/painel/components/CardsDeSaldo';
import { GastosPorCategoria } from '@/features/painel/components/GastosPorCategoria';
import { LinhasDoAno } from '@/features/painel/components/LinhasDoAno';
import { ProximosVencimentos } from '@/features/painel/components/ProximosVencimentos';
import { SemConta } from '@/features/painel/components/SemConta';
import { useContas } from '@/hooks/useContas';

/**
 * A tela inicial (ADR 0028). Cada bloco carrega e falha sozinho: um erro nos vencimentos não esconde os saldos. As
 * contas só decidem se o convite de criar a primeira aparece; se elas falharem, os blocos aparecem assim mesmo.
 */
export function Painel() {
  const contas = useContas();
  const semConta = contas.isSuccess && contas.data.length === 0;

  return (
    <section className="space-y-6">
      <CabecalhoTela comMes titulo="Painel" />
      {contas.isPending ? (
        <Carregando />
      ) : semConta ? (
        <SemConta />
      ) : (
        <>
          <CardsDeSaldo />
          <ProximosVencimentos />
          <div className="grid gap-6 lg:grid-cols-[minmax(0,2fr)_minmax(0,3fr)]">
            <BarrasDoMes />
            <GastosPorCategoria />
          </div>
          <LinhasDoAno />
        </>
      )}
    </section>
  );
}
