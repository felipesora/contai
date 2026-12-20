import type { Cartao } from '@/api/cartoes';
import { Alerta } from '@/components/ui/Alerta';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import {
  useCartoesArquivados,
  useDesarquivarCartao,
} from '@/features/cartao/hooks/useCartoesEscrita';
import { mensagemErro } from '@/lib/errosApi';
import { LINK_SECUNDARIO } from '@/lib/estilos';

export function CartoesArquivados() {
  const cartoes = useCartoesArquivados();

  return (
    <section className="space-y-6">
      <CabecalhoTela
        titulo="Cartões arquivados"
        subtitulo="Não recebem compras. As faturas antigas continuam."
        voltarPara="/cartoes"
      />

      {cartoes.isPending && <Carregando texto="Carregando cartões arquivados…" />}

      {cartoes.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar os cartões arquivados: ${mensagemErro(cartoes.error)}`}
          aoTentarDeNovo={() => cartoes.refetch()}
        />
      )}

      {cartoes.isSuccess && cartoes.data.length === 0 && (
        <Vazio>Você não tem cartões arquivados.</Vazio>
      )}

      {cartoes.isSuccess && cartoes.data.length > 0 && (
        <ul
          aria-label="Cartões arquivados"
          className="divide-y divide-borda rounded-2xl border border-borda bg-superficie"
        >
          {cartoes.data.map((cartao) => (
            <LinhaArquivada key={cartao.id} cartao={cartao} />
          ))}
        </ul>
      )}
    </section>
  );
}

function LinhaArquivada({ cartao }: { cartao: Cartao }) {
  // Cada linha com a sua: só ela fica desativada enquanto desarquiva
  const desarquivar = useDesarquivarCartao();
  return (
    <li className="space-y-2 p-4">
      <div className="flex items-center justify-between gap-3">
        <div className="min-w-0">
          <p className="font-medium">
            <LinkTexto to={`/cartoes/${cartao.id}`}>{cartao.nome}</LinkTexto>
          </p>
          <p className="text-sm text-texto-suave">Paga com {cartao.conta.nome}</p>
        </div>
        <button
          type="button"
          aria-label={`Desarquivar ${cartao.nome}`}
          className={`${LINK_SECUNDARIO} shrink-0`}
          disabled={desarquivar.isPending}
          onClick={() => desarquivar.mutate(cartao.id)}
        >
          {desarquivar.isPending ? 'Desarquivando…' : 'Desarquivar'}
        </button>
      </div>
      {desarquivar.isError && <Alerta tipo="erro">{mensagemErro(desarquivar.error)}</Alerta>}
    </li>
  );
}
