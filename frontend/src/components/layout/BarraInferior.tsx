import type { ReactNode } from 'react';
import { Link, matchPath, NavLink, useLocation } from 'react-router-dom';
import { IconeAdicionar, IconeMais } from '@/components/ui/Icones';
import { estadoDeVolta } from '@/lib/voltarPara';
import {
  CARTOES,
  ITENS_DO_MAIS,
  LANCAMENTOS,
  NOVO_LANCAMENTO,
  PAINEL,
  TELA_MAIS,
  type ItemMenu,
} from './itensDoMenu';

/** `rotasDoMais`: as que vêm das features, além das que a tela "Mais" sempre tem. */
type Props = { rotasDoMais: string[] };

/** Navegação do celular (abaixo de md). A folga embaixo é a área do gesto de início do iPhone. */
export function BarraInferior({ rotasDoMais }: Props) {
  const { pathname, search } = useLocation();
  // No celular, é o único "Novo lançamento" da tela Lançamentos: volta para ela com os filtros ligados
  const estado = pathname === LANCAMENTOS.para ? estadoDeVolta('lancamentos', search) : undefined;
  return (
    <nav
      aria-label="Menu do celular"
      className="flex shrink-0 items-center border-t border-borda bg-superficie px-1.5 pt-1.5 pb-[max(0.5rem,env(safe-area-inset-bottom))] md:hidden"
    >
      <ItemDaBarra item={PAINEL} />
      <ItemDaBarra item={LANCAMENTOS} />
      <div className="flex min-w-0 flex-auto justify-center">
        <Link
          to={NOVO_LANCAMENTO}
          state={estado}
          aria-label="Novo lançamento"
          className="grid size-12 place-items-center rounded-2xl bg-destaque text-destaque-texto hover:bg-destaque-claro"
        >
          <IconeAdicionar />
        </Link>
      </div>
      <ItemDaBarra item={CARTOES} />
      <LinkMais rotas={[...ITENS_DO_MAIS.map((item) => item.para), ...rotasDoMais]} />
    </nav>
  );
}

// Largura pelo conteúdo (flex-auto): em cinco partes iguais, "Lançamentos" seria cortado
const estilo = (ativo: boolean) =>
  `flex min-h-12 min-w-0 flex-auto flex-col items-center justify-center gap-0.5 rounded-xl text-[11px] font-semibold ${
    ativo ? 'text-marca' : 'text-texto-suave'
  }`;

function ItemDaBarra({ item: { para, rotulo, Icone } }: { item: ItemMenu }) {
  return (
    <NavLink to={para} end={para === '/'} className={({ isActive }) => estilo(isActive)}>
      <Conteudo icone={<Icone />} rotulo={rotulo} />
    </NavLink>
  );
}

/** Fica destacado também dentro das telas que ele abre: sem isso, em Contas nada apareceria marcado. */
function LinkMais({ rotas }: { rotas: string[] }) {
  const { pathname } = useLocation();
  const naTelaMais = pathname === TELA_MAIS;
  const dentroDele = rotas.some((rota) => matchPath({ path: rota, end: false }, pathname));

  return (
    <Link
      to={TELA_MAIS}
      aria-current={naTelaMais ? 'page' : dentroDele ? 'true' : undefined}
      className={estilo(naTelaMais || dentroDele)}
    >
      <Conteudo icone={<IconeMais />} rotulo="Mais" />
    </Link>
  );
}

function Conteudo({ icone, rotulo }: { icone: ReactNode; rotulo: string }) {
  return (
    <>
      {icone}
      <span className="max-w-full truncate">{rotulo}</span>
    </>
  );
}
