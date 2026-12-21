import { useState } from 'react';
import { Link } from 'react-router-dom';
import { ApiError } from '@/api/client';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { DialogoConfirmacao } from '@/components/ui/DialogoConfirmacao';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { IconeArquivar, IconeEditar, IconeExcluir } from '@/components/ui/Icones';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Valor } from '@/components/ui/Valor';
import { Vazio } from '@/components/ui/Vazio';
import {
  useArquivarCategoria,
  useExcluirCategoria,
  useTotaisDoMes,
} from '@/features/categoria/hooks/useCategoriasEscrita';
import { montarGrupos, type Grupo, type LinhaDoGrupo } from '@/features/categoria/lib/montarGrupos';
import { useCategorias } from '@/hooks/useCategorias';
import { useMes } from '@/hooks/useMes';
import { mensagemErro } from '@/lib/errosApi';
import { LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';
import { formatarMes } from '@/lib/mes';

const ACAO_DA_LINHA =
  'inline-flex size-10 items-center justify-center rounded-campo text-texto-suave transition-colors hover:bg-fundo hover:text-texto';

type CategoriaDaLinha = NonNullable<LinhaDoGrupo['categoria']>;
type Dialogo = { acao: 'excluir' | 'arquivar'; categoria: CategoriaDaLinha };

export function Categorias() {
  const { mes } = useMes();
  const ativas = useCategorias();
  const totais = useTotaisDoMes(mes);
  const [dialogo, setDialogo] = useState<Dialogo | null>(null);

  const consultaComErro = ativas.isError ? ativas : totais.isError ? totais : null;
  const carregado = ativas.isSuccess && totais.isSuccess;
  const semNada = carregado && ativas.data.length === 0 && totais.data.length === 0;

  return (
    <section className="space-y-6">
      <CabecalhoTela
        comMes
        titulo="Categorias"
        subtitulo={<span className="first-letter:uppercase">Total de {formatarMes(mes)}</span>}
        acoes={
          <>
            <Link to="/categorias/nova" className={LINK_PRIMARIO}>
              Nova categoria
            </Link>
            <Link to="/categorias/arquivadas" className={LINK_SECUNDARIO}>
              Categorias arquivadas
            </Link>
          </>
        }
      />

      {consultaComErro && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar as categorias: ${mensagemErro(consultaComErro.error)}`}
          aoTentarDeNovo={() => {
            if (ativas.isError) ativas.refetch();
            if (totais.isError) totais.refetch();
          }}
        />
      )}

      {!consultaComErro && !carregado && <Carregando texto="Carregando categorias…" />}

      {semNada && (
        <Vazio>
          <p>Você ainda não tem categorias.</p>
          <LinkTexto to="/categorias/nova" className="mt-2 inline-block">
            Criar a primeira categoria
          </LinkTexto>
        </Vazio>
      )}

      {carregado &&
        !semNada &&
        montarGrupos(ativas.data, totais.data).map((grupo) => (
          <GrupoDeCategorias
            key={grupo.tipo}
            grupo={grupo}
            aoArquivar={(categoria) => setDialogo({ acao: 'arquivar', categoria })}
            aoExcluir={(categoria) => setDialogo({ acao: 'excluir', categoria })}
          />
        ))}

      {dialogo && (
        <DialogosDaCategoria
          key={dialogo.categoria.id}
          dialogo={dialogo}
          aoTrocar={setDialogo}
          aoFechar={() => setDialogo(null)}
        />
      )}
    </section>
  );
}

type PropsGrupo = {
  grupo: Grupo;
  aoArquivar: (categoria: CategoriaDaLinha) => void;
  aoExcluir: (categoria: CategoriaDaLinha) => void;
};

function GrupoDeCategorias({ grupo, aoArquivar, aoExcluir }: PropsGrupo) {
  return (
    <div className="space-y-3">
      <div className="flex items-baseline justify-between gap-3">
        <h2 className="text-lg font-semibold">{grupo.titulo}</h2>
        <Valor valor={grupo.total} className="font-semibold" />
      </div>
      <ul
        aria-label={grupo.titulo}
        className="divide-y divide-borda rounded-2xl border border-borda bg-superficie"
      >
        {grupo.linhas.map((linha) => (
          <LinhaDaCategoria
            key={linha.categoria?.id ?? 'sem-categoria'}
            linha={linha}
            aoArquivar={aoArquivar}
            aoExcluir={aoExcluir}
          />
        ))}
      </ul>
    </div>
  );
}

type PropsLinha = {
  linha: LinhaDoGrupo;
  aoArquivar: (categoria: CategoriaDaLinha) => void;
  aoExcluir: (categoria: CategoriaDaLinha) => void;
};

function LinhaDaCategoria({ linha, aoArquivar, aoExcluir }: PropsLinha) {
  const { categoria, total } = linha;
  // "Sem categoria" não é uma categoria de verdade, e a arquivada só aparece pelo total do mês.
  const comAcoes = categoria !== null && !categoria.arquivada;

  return (
    <li className="flex items-center justify-between gap-3 p-4">
      <div className="min-w-0 flex-1">
        <p className={`font-medium ${categoria ? '' : 'text-texto-suave'}`}>
          {categoria?.nome ?? 'Sem categoria'}
        </p>
        {categoria?.arquivada && <p className="text-sm text-texto-suave">Arquivada</p>}
      </div>
      <Valor valor={total} className="font-semibold" />
      {/* Ações sempre visíveis, para o celular. */}
      {comAcoes && (
        <div className="flex shrink-0">
          <Link
            to={`/categorias/${categoria.id}/editar`}
            aria-label={`Editar ${categoria.nome}`}
            className={ACAO_DA_LINHA}
          >
            <IconeEditar />
          </Link>
          <button
            type="button"
            aria-label={`Arquivar ${categoria.nome}`}
            className={ACAO_DA_LINHA}
            onClick={() => aoArquivar(categoria)}
          >
            <IconeArquivar />
          </button>
          <button
            type="button"
            aria-label={`Excluir ${categoria.nome}`}
            className={`${ACAO_DA_LINHA} hover:text-erro`}
            onClick={() => aoExcluir(categoria)}
          >
            <IconeExcluir />
          </button>
        </div>
      )}
    </li>
  );
}

type PropsDialogos = {
  dialogo: Dialogo;
  aoTrocar: (dialogo: Dialogo) => void;
  aoFechar: () => void;
};

/**
 * Excluir só funciona sem lançamentos. Com lançamentos a API responde 422, e o caminho é arquivar:
 * o diálogo troca para o de arquivar, explicando por quê.
 */
function DialogosDaCategoria({ dialogo, aoTrocar, aoFechar }: PropsDialogos) {
  const { categoria } = dialogo;
  const excluir = useExcluirCategoria();
  const arquivar = useArquivarCategoria();
  const [temLancamentos, setTemLancamentos] = useState(false);

  if (dialogo.acao === 'excluir') {
    return (
      <DialogoConfirmacao
        titulo="Excluir categoria"
        textoConfirmar="Excluir categoria"
        perigo
        confirmando={excluir.isPending}
        erro={excluir.isError ? mensagemErro(excluir.error) : undefined}
        aoConfirmar={() =>
          excluir.mutate(categoria.id, {
            onSuccess: aoFechar,
            onError: (erro) => {
              if (erro instanceof ApiError && erro.status === 422) {
                excluir.reset();
                setTemLancamentos(true);
                aoTrocar({ acao: 'arquivar', categoria });
              }
            },
          })
        }
        aoCancelar={aoFechar}
      >
        A categoria {categoria.nome} será excluída. Só dá para excluir uma categoria que nenhum
        lançamento usa.
      </DialogoConfirmacao>
    );
  }

  return (
    <DialogoConfirmacao
      titulo="Arquivar categoria"
      textoConfirmar="Arquivar categoria"
      confirmando={arquivar.isPending}
      erro={arquivar.isError ? mensagemErro(arquivar.error) : undefined}
      aoConfirmar={() => arquivar.mutate(categoria.id, { onSuccess: aoFechar })}
      aoCancelar={aoFechar}
    >
      {temLancamentos && (
        <p className="mb-2">
          A categoria {categoria.nome} tem lançamentos e por isso não pode ser excluída. Você pode
          arquivá-la.
        </p>
      )}
      <p>
        Ao arquivar, a categoria deixa de aparecer como opção nos lançamentos. Os lançamentos
        antigos continuam com ela. Ela fica em Categorias › Categorias arquivadas, onde dá para
        desarquivar.
      </p>
    </DialogoConfirmacao>
  );
}
