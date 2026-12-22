import { useRef } from 'react';
import type { Cartao } from '@/api/cartoes';
import { Alerta } from '@/components/ui/Alerta';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Card } from '@/components/ui/Card';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { SkeletonDeCards } from '@/components/ui/SkeletonDeCards';
import { Vazio } from '@/components/ui/Vazio';
import { IconeCartao } from '@/features/cartao/components/IconeCartao';
import {
  useCartoesArquivados,
  useDesarquivarCartao,
} from '@/features/cartao/hooks/useCartoesEscrita';
import { useAviso } from '@/hooks/useAviso';
import { mensagemErro } from '@/lib/errosApi';
import { AREA_DE_TOQUE, GRADE_DE_CARDS, LINK_SECUNDARIO } from '@/lib/estilos';

export function CartoesArquivados() {
  const cartoes = useCartoesArquivados();
  // Desarquivar tira o card da tela, com o botão que tinha o foco
  const tituloDaLista = useRef<HTMLHeadingElement>(null);

  return (
    <section className="space-y-6">
      <CabecalhoTela
        titulo="Cartões arquivados"
        subtitulo="Não recebem compras. As faturas antigas continuam."
        voltarPara="/cartoes"
      />

      {cartoes.isPending && <SkeletonDeCards texto="Carregando cartões arquivados…" />}

      {cartoes.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar os cartões arquivados: ${mensagemErro(cartoes.error)}`}
          aoTentarDeNovo={() => cartoes.refetch()}
        />
      )}

      {cartoes.isSuccess && (
        <h2 ref={tituloDaLista} tabIndex={-1} className="sr-only">
          Lista de arquivados
        </h2>
      )}
      {cartoes.isSuccess && cartoes.data.length === 0 && (
        <Vazio>Você não tem cartões arquivados.</Vazio>
      )}

      {cartoes.isSuccess && cartoes.data.length > 0 && (
        <ul aria-label="Cartões arquivados" className={GRADE_DE_CARDS}>
          {cartoes.data.map((cartao) => (
            <CardArquivado
              key={cartao.id}
              cartao={cartao}
              aoDesarquivar={() => tituloDaLista.current?.focus()}
            />
          ))}
        </ul>
      )}
    </section>
  );
}

type PropsCard = { cartao: Cartao; aoDesarquivar: () => void };

function CardArquivado({ cartao, aoDesarquivar }: PropsCard) {
  // Cada card com a sua: só ele fica desativado enquanto desarquiva
  const desarquivar = useDesarquivarCartao();
  const avisar = useAviso();

  // mutateAsync, e não o onSuccess do mutate: a lista recarrega antes, e o React Query não o chama com o card já fora
  const aoClicar = () =>
    desarquivar.mutateAsync(cartao.id).then(
      () => {
        avisar(`Cartão ${cartao.nome} desarquivado.`);
        aoDesarquivar();
      },
      () => {}, // O erro aparece no card
    );

  return (
    <Card como="li" className="min-w-0 space-y-4 p-5">
      <div className="flex items-center gap-3">
        <IconeCartao />
        <div className="min-w-0">
          <h3 className="font-semibold break-words">
            <LinkTexto to={`/cartoes/${cartao.id}`} className={AREA_DE_TOQUE}>
              {cartao.nome}
            </LinkTexto>
          </h3>
          <p className="text-sm break-words text-texto-suave">Paga com {cartao.conta.nome}</p>
        </div>
      </div>
      <button
        type="button"
        aria-label={`Desarquivar ${cartao.nome}`}
        className={LINK_SECUNDARIO}
        disabled={desarquivar.isPending}
        onClick={aoClicar}
      >
        {desarquivar.isPending ? 'Desarquivando…' : 'Desarquivar'}
      </button>
      {desarquivar.isError && <Alerta tipo="erro">{mensagemErro(desarquivar.error)}</Alerta>}
    </Card>
  );
}
