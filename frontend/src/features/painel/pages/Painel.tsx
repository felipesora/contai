import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { BarrasDoMes } from '@/features/painel/components/BarrasDoMes';
import { CardsDeSaldo } from '@/features/painel/components/CardsDeSaldo';
import { EsqueletoDoPainel } from '@/features/painel/components/Esqueletos';
import { GastosPorCategoria } from '@/features/painel/components/GastosPorCategoria';
import { LinhasDoAno } from '@/features/painel/components/LinhasDoAno';
import { ProximosVencimentos } from '@/features/painel/components/ProximosVencimentos';
import { SemConta } from '@/features/painel/components/SemConta';
import { GRADE_DOS_BLOCOS, GRADE_DOS_GRAFICOS } from '@/features/painel/lib/grades';
import { temPrevisto } from '@/features/painel/lib/vencimentos';
import { useContas } from '@/hooks/useContas';
import { useInvestimentos } from '@/hooks/useInvestimentos';
import { useMes } from '@/hooks/useMes';

/**
 * A tela inicial (ADR 0028). Cada bloco carrega e falha sozinho: um erro nos vencimentos não esconde os saldos. As
 * contas só decidem se o convite de criar a primeira aparece; se elas falharem, os blocos aparecem assim mesmo.
 */
export function Painel() {
  const { mes } = useMes();
  const contas = useContas();
  const semContas = contas.isSuccess && contas.data.length === 0;
  // Quem só tem investimentos continua vendo o total deles. Se a busca falhar, os blocos aparecem assim mesmo
  const investimentos = useInvestimentos({ ativo: semContas });
  const semNada = semContas && investimentos.isSuccess && investimentos.data.produtos.length === 0;

  return (
    <section className="space-y-5">
      <CabecalhoTela comMes titulo="Painel" />
      {contas.isPending || (semContas && investimentos.isPending) ? (
        <EsqueletoDoPainel comPrevisto={temPrevisto(mes)} />
      ) : semNada ? (
        <SemConta />
      ) : (
        <>
          <CardsDeSaldo />
          <div className={GRADE_DOS_BLOCOS}>
            <ProximosVencimentos />
            <GastosPorCategoria />
          </div>
          <div className={GRADE_DOS_GRAFICOS}>
            <BarrasDoMes />
            <LinhasDoAno />
          </div>
        </>
      )}
    </section>
  );
}
