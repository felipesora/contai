import { Link, useParams } from 'react-router-dom';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { Vazio } from '@/components/ui/Vazio';
import type { Conta } from '@/features/conta/api/contas';
import { CabecalhoTela } from '@/features/conta/components/CabecalhoTela';
import { ComConta } from '@/features/conta/components/ComConta';
import { Valor } from '@/features/conta/components/Valor';
import { useExtrato } from '@/features/conta/hooks/useContas';
import { LINK_PRIMARIO, LINK_SECUNDARIO } from '@/features/conta/lib/estilos';
import {
  ROTULOS_TIPO_CONTA,
  rotuloDoTipo,
  tituloDoLancamento,
} from '@/features/conta/lib/regrasConta';
import { useMes } from '@/hooks/useMes';
import { mensagemErro } from '@/lib/errosApi';
import { formatarData } from '@/lib/formatadores';
import { formatarMes } from '@/lib/mes';

export function ExtratoConta() {
  const { contaId = '' } = useParams();
  return (
    <section className="space-y-6">
      <ComConta contaId={contaId}>{(conta) => <Extrato conta={conta} />}</ComConta>
    </section>
  );
}

function Extrato({ conta }: { conta: Conta }) {
  const { mes } = useMes();
  const extrato = useExtrato(conta.id, mes);

  return (
    <>
      <CabecalhoTela
        titulo={conta.nome}
        subtitulo={[ROTULOS_TIPO_CONTA[conta.tipo], conta.produto, conta.instituicao]
          .filter(Boolean)
          .join(' · ')}
        voltarPara="/contas"
        acoes={
          <>
            <Link to={`/contas/${conta.id}/lancamentos/novo`} className={LINK_PRIMARIO}>
              Novo lançamento
            </Link>
            <Link to={`/contas/${conta.id}/transferencias/nova`} className={LINK_SECUNDARIO}>
              Transferir
            </Link>
          </>
        }
      />

      <div className="flex flex-wrap items-end justify-between gap-4 rounded-2xl border border-borda bg-superficie p-5">
        <div>
          <p className="text-sm text-texto-suave">Saldo atual</p>
          <p className="text-3xl font-bold" data-testid="saldo-atual">
            <Valor valor={conta.saldoAtual} />
          </p>
          <p className="mt-1 text-xs text-texto-suave">
            Você informou <Valor valor={conta.saldoInformado} /> em{' '}
            {formatarData(conta.dataReferencia)}.
          </p>
        </div>
        <Link to={`/contas/${conta.id}/saldo-hoje`} className={LINK_SECUNDARIO}>
          Corrigir saldo de hoje
        </Link>
      </div>

      <div className="space-y-3">
        <h2 className="text-lg font-semibold first-letter:uppercase">
          Extrato de {formatarMes(mes)}
        </h2>

        {extrato.isPending && <Carregando texto="Carregando extrato…" />}

        {extrato.isError && (
          <ErroAoCarregar
            mensagem={`Não foi possível carregar o extrato: ${mensagemErro(extrato.error)}`}
            aoTentarDeNovo={() => extrato.refetch()}
          />
        )}

        {extrato.isSuccess && extrato.data.length === 0 && (
          <Vazio>Nenhum lançamento em {formatarMes(mes)}.</Vazio>
        )}

        {extrato.isSuccess && extrato.data.length > 0 && (
          <ul
            aria-label="Lançamentos do mês"
            className="divide-y divide-borda rounded-2xl border border-borda bg-superficie"
          >
            {extrato.data.map((lancamento) => (
              <li key={lancamento.id} className="flex items-center justify-between gap-4 p-4">
                <div className="min-w-0">
                  <p className="font-medium">{tituloDoLancamento(lancamento)}</p>
                  <p className="text-sm text-texto-suave">
                    {formatarData(lancamento.data)} · {rotuloDoTipo(lancamento)}
                  </p>
                </div>
                <Valor valor={lancamento.valor} className="font-semibold" />
              </li>
            ))}
          </ul>
        )}
      </div>
    </>
  );
}
