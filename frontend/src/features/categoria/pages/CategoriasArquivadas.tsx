import type { Categoria } from '@/api/categorias';
import { Alerta } from '@/components/ui/Alerta';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { Vazio } from '@/components/ui/Vazio';
import {
  useCategoriasArquivadas,
  useDesarquivarCategoria,
} from '@/features/categoria/hooks/useCategoriasEscrita';
import { ROTULOS_TIPO_CATEGORIA } from '@/features/categoria/lib/esquemasCategoria';
import { mensagemErro } from '@/lib/errosApi';
import { LINK_SECUNDARIO } from '@/lib/estilos';

export function CategoriasArquivadas() {
  const categorias = useCategoriasArquivadas();

  return (
    <section className="space-y-6">
      <CabecalhoTela
        titulo="Categorias arquivadas"
        subtitulo="Não aparecem como opção nos lançamentos. Os lançamentos antigos continuam com elas."
        voltarPara="/categorias"
      />

      {categorias.isPending && <Carregando texto="Carregando categorias arquivadas…" />}

      {categorias.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar as categorias arquivadas: ${mensagemErro(categorias.error)}`}
          aoTentarDeNovo={() => categorias.refetch()}
        />
      )}

      {categorias.isSuccess && categorias.data.length === 0 && (
        <Vazio>Você não tem categorias arquivadas.</Vazio>
      )}

      {categorias.isSuccess && categorias.data.length > 0 && (
        <ul
          aria-label="Categorias arquivadas"
          className="divide-y divide-borda rounded-2xl border border-borda bg-superficie"
        >
          {categorias.data.map((categoria) => (
            <LinhaArquivada key={categoria.id} categoria={categoria} />
          ))}
        </ul>
      )}
    </section>
  );
}

function LinhaArquivada({ categoria }: { categoria: Categoria }) {
  const desarquivar = useDesarquivarCategoria();
  return (
    <li className="space-y-2 p-4">
      <div className="flex items-center justify-between gap-3">
        <div className="min-w-0">
          <p className="font-medium">{categoria.nome}</p>
          <p className="text-sm text-texto-suave">{ROTULOS_TIPO_CATEGORIA[categoria.tipo]}</p>
        </div>
        <button
          type="button"
          aria-label={`Desarquivar ${categoria.nome}`}
          className={`${LINK_SECUNDARIO} shrink-0`}
          disabled={desarquivar.isPending}
          onClick={() => desarquivar.mutate(categoria.id)}
        >
          {desarquivar.isPending ? 'Desarquivando…' : 'Desarquivar'}
        </button>
      </div>
      {desarquivar.isError && <Alerta tipo="erro">{mensagemErro(desarquivar.error)}</Alerta>}
    </li>
  );
}
