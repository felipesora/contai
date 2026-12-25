import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import type { Usuario } from '@/features/auth/api/auth';
import { useSessao } from '@/features/auth/hooks/useSessao';
import type { Vencimento } from '@/features/painel/api/painel';
import { BarrasDoMes } from '@/features/painel/components/BarrasDoMes';
import { CarteiraDoPainel } from '@/features/painel/components/CarteiraDoPainel';
import { CardsDeSaldo } from '@/features/painel/components/CardsDeSaldo';
import { EsqueletoDoPainel } from '@/features/painel/components/Esqueletos';
import { GastosPorCategoria } from '@/features/painel/components/GastosPorCategoria';
import { LinhasDoAno } from '@/features/painel/components/LinhasDoAno';
import { ProximosVencimentos } from '@/features/painel/components/ProximosVencimentos';
import { SemConta } from '@/features/painel/components/SemConta';
import { useCarteira } from '@/features/painel/hooks/useCarteira';
import { GRADE_DOS_BLOCOS, GRADE_DOS_GRAFICOS } from '@/features/painel/lib/grades';
import { temPrevisto } from '@/features/painel/lib/vencimentos';
import { useContas } from '@/hooks/useContas';
import { useDialogoDaLista } from '@/hooks/useDialogoDaLista';
import { useInvestimentos } from '@/hooks/useInvestimentos';
import { useMes } from '@/hooks/useMes';
import { mesDaData } from '@/lib/datas';

/**
 * A tela inicial (ADR 0028). Cada bloco carrega e falha sozinho: um erro nos vencimentos não esconde os saldos. As
 * contas só decidem se o convite de criar a primeira aparece; se elas falharem, os blocos aparecem assim mesmo.
 */
export function Painel() {
  const { data: usuario } = useSessao({ buscarAoMontar: false });
  if (!usuario) return null;
  // A key separa o que a carteira lembra quando a sessão muda de pessoa com o painel aberto (login em outra aba)
  return <PainelDoUsuario key={usuario.id} usuario={usuario} />;
}

function PainelDoUsuario({ usuario }: { usuario: Usuario }) {
  const carteira = useCarteira(usuario.id);
  const { tituloDaLista: titulo, ...pagamento } = useDialogoDaLista<Vencimento>();
  const { mes } = useMes();
  const contas = useContas();
  const semContas = contas.isSuccess && contas.data.length === 0;
  // Quem só tem investimentos continua vendo o total deles. Se a busca falhar, os blocos aparecem assim mesmo
  const investimentos = useInvestimentos({ ativo: semContas });
  const semNada = semContas && investimentos.isSuccess && investimentos.data.produtos.length === 0;

  return (
    <section className="space-y-5">
      <CabecalhoTela comMes titulo="Painel" refDoTitulo={titulo} />
      {contas.isPending || (semContas && investimentos.isPending) ? (
        <EsqueletoDoPainel
          comPrevisto={temPrevisto(mes)}
          comCarteira={mes === mesDaData(carteira.hoje) && !carteira.fechadaHoje}
        />
      ) : semNada ? (
        <SemConta />
      ) : (
        <>
          <CarteiraDoPainel
            nome={usuario.nome}
            carteira={carteira}
            pagamento={pagamento}
            aoFechar={() => titulo.current?.focus()}
          />
          <CardsDeSaldo />
          <div className={GRADE_DOS_BLOCOS}>
            <ProximosVencimentos aoConcluir={carteira.pagouPelaLista} />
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
