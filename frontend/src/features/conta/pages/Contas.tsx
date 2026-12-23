import { Link } from 'react-router-dom';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { SkeletonDeCards } from '@/components/ui/SkeletonDeCards';
import { Vazio } from '@/components/ui/Vazio';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { ListaDeContas } from '@/features/conta/components/ListaDeContas';
import { Valor } from '@/components/ui/Valor';
import { useContas } from '@/hooks/useContas';
import { LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';
import { saldoDisponivel } from '@/features/conta/lib/regrasConta';
import { mensagemErro } from '@/lib/errosApi';

export function Contas() {
  const contas = useContas();

  return (
    <section className="space-y-6">
      <CabecalhoTela
        comValores
        titulo="Contas"
        subtitulo="Onde está o seu dinheiro hoje."
        acoes={
          <>
            <Link to="/contas/nova" className={LINK_PRIMARIO}>
              Nova conta
            </Link>
            <Link to="/contas/arquivadas" className={LINK_SECUNDARIO}>
              Contas arquivadas
            </Link>
          </>
        }
      />

      {contas.isPending && <SkeletonDeCards texto="Carregando contas…" />}

      {contas.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar as contas: ${mensagemErro(contas.error)}`}
          aoTentarDeNovo={() => contas.refetch()}
        />
      )}

      {contas.isSuccess && contas.data.length === 0 && (
        <Vazio>
          <p>Você ainda não tem contas.</p>
          <LinkTexto to="/contas/nova" className="mt-2 inline-block">
            Criar a primeira conta
          </LinkTexto>
          <p className="mt-4 text-sm">
            Seus investimentos ficam na <LinkTexto to="/investimentos">tela deles</LinkTexto>.
          </p>
        </Vazio>
      )}

      {contas.isSuccess && contas.data.length > 0 && (
        <>
          <div className="rounded-card bg-petroleo p-5 text-white">
            <p className="text-sm text-white/80">Saldo disponível</p>
            <p className="text-3xl font-bold tabular-nums" data-testid="saldo-disponivel">
              <Valor valor={saldoDisponivel(contas.data)} className="text-white" />
            </p>
            <p className="mt-1 text-xs text-white/70">
              Soma das contas. Investimentos ficam na{' '}
              <Link to="/investimentos" className="font-semibold text-white underline">
                tela deles
              </Link>
              .
            </p>
          </div>

          <ListaDeContas contas={contas.data} rotulo="Contas ativas" />
        </>
      )}
    </section>
  );
}
