import { useRef } from 'react';
import type { Categoria } from '@/api/categorias';
import { Alerta } from '@/components/ui/Alerta';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Card } from '@/components/ui/Card';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { IconeCategoria } from '@/components/ui/IconeCategoria';
import { LinhaDeLista } from '@/components/ui/LinhaDeLista';
import { SkeletonDeLista } from '@/components/ui/Skeleton';
import { Vazio } from '@/components/ui/Vazio';
import {
  useCategoriasArquivadas,
  useDesarquivarCategoria,
} from '@/features/categoria/hooks/useCategoriasEscrita';
import { ROTULOS_TIPO_CATEGORIA } from '@/features/categoria/lib/esquemasCategoria';
import { useAviso } from '@/hooks/useAviso';
import { mensagemErro } from '@/lib/errosApi';
import { LINK_SECUNDARIO } from '@/lib/estilos';

export function CategoriasArquivadas() {
  const categorias = useCategoriasArquivadas();
  // Desarquivar tira a linha da tela, com o botão que tinha o foco
  const tituloDaLista = useRef<HTMLHeadingElement>(null);

  return (
    <section className="space-y-6">
      <CabecalhoTela
        titulo="Categorias arquivadas"
        subtitulo="Não aparecem como opção nos lançamentos. Os lançamentos antigos continuam com elas."
        voltarPara="/categorias"
      />

      {categorias.isPending && <SkeletonDeLista texto="Carregando categorias arquivadas…" />}

      {categorias.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar as categorias arquivadas: ${mensagemErro(categorias.error)}`}
          aoTentarDeNovo={() => categorias.refetch()}
        />
      )}

      {categorias.isSuccess && (
        <h2 ref={tituloDaLista} tabIndex={-1} className="sr-only">
          Lista de arquivadas
        </h2>
      )}
      {categorias.isSuccess && categorias.data.length === 0 && (
        <Vazio>Você não tem categorias arquivadas.</Vazio>
      )}

      {categorias.isSuccess && categorias.data.length > 0 && (
        <Card como="ul" aria-label="Categorias arquivadas" className="divide-y divide-borda">
          {categorias.data.map((categoria) => (
            <LinhaArquivada
              key={categoria.id}
              categoria={categoria}
              aoDesarquivar={() => tituloDaLista.current?.focus()}
            />
          ))}
        </Card>
      )}
    </section>
  );
}

type PropsLinha = { categoria: Categoria; aoDesarquivar: () => void };

function LinhaArquivada({ categoria, aoDesarquivar }: PropsLinha) {
  // Cada linha com a sua: só ela fica desativada enquanto desarquiva
  const desarquivar = useDesarquivarCategoria();
  const avisar = useAviso();

  // mutateAsync, e não o onSuccess do mutate: a lista recarrega antes, e o React Query não o chama com a linha já fora
  const aoClicar = () =>
    desarquivar.mutateAsync(categoria.id).then(
      () => {
        avisar(`Categoria ${categoria.nome} desarquivada.`);
        aoDesarquivar();
      },
      () => {}, // O erro aparece na linha
    );

  return (
    <LinhaDeLista
      icone={<IconeCategoria nome={categoria.nome} />}
      titulo={categoria.nome}
      detalhe={ROTULOS_TIPO_CATEGORIA[categoria.tipo]}
      acoes={
        <button
          type="button"
          aria-label={`Desarquivar ${categoria.nome}`}
          className={`${LINK_SECUNDARIO} mr-2`}
          disabled={desarquivar.isPending}
          onClick={aoClicar}
        >
          {desarquivar.isPending ? 'Desarquivando…' : 'Desarquivar'}
        </button>
      }
      rodape={desarquivar.isError && <Alerta tipo="erro">{mensagemErro(desarquivar.error)}</Alerta>}
    />
  );
}
