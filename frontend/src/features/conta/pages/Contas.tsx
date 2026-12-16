import { Link } from 'react-router-dom';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import { CabecalhoTela } from '@/features/conta/components/CabecalhoTela';
import { Valor } from '@/features/conta/components/Valor';
import { useContas } from '@/features/conta/hooks/useContas';
import { LINK_PRIMARIO } from '@/features/conta/lib/estilos';
import { ROTULOS_TIPO_CONTA, saldoDisponivel } from '@/features/conta/lib/regrasConta';
import { mensagemErro } from '@/lib/errosApi';

export function Contas() {
  const contas = useContas();

  return (
    <section className="space-y-6">
      <CabecalhoTela
        titulo="Contas"
        subtitulo="Onde está o seu dinheiro hoje."
        acoes={
          <Link to="/contas/nova" className={LINK_PRIMARIO}>
            Nova conta
          </Link>
        }
      />

      {contas.isPending && <Carregando texto="Carregando contas…" />}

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
        </Vazio>
      )}

      {contas.isSuccess && contas.data.length > 0 && (
        <>
          <div className="rounded-2xl bg-marca p-5 text-white">
            <p className="text-sm text-white/80">Saldo disponível</p>
            <p className="text-3xl font-bold tabular-nums" data-testid="saldo-disponivel">
              <Valor valor={saldoDisponivel(contas.data)} className="text-white" />
            </p>
            <p className="mt-1 text-xs text-white/70">Soma das contas, sem os investimentos.</p>
          </div>

          <ul className="space-y-3">
            {contas.data.map((conta) => (
              <li key={conta.id}>
                <Link
                  to={`/contas/${conta.id}`}
                  className="flex items-center justify-between gap-4 rounded-2xl border border-borda bg-superficie p-4 hover:border-marca"
                >
                  <div className="min-w-0">
                    <p className="font-semibold">{conta.nome}</p>
                    <p className="text-sm text-texto-suave">
                      {[ROTULOS_TIPO_CONTA[conta.tipo], conta.produto, conta.instituicao]
                        .filter(Boolean)
                        .join(' · ')}
                    </p>
                  </div>
                  <Valor valor={conta.saldoAtual} className="font-semibold" />
                </Link>
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  );
}
