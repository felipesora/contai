import { useId, type ReactNode } from 'react';
import { Link, NavLink } from 'react-router-dom';
import { IconeAdicionar, IconeExpandirMenu, IconeRecolherMenu } from '@/components/ui/Icones';
import { AnelDaMarca, Logo } from '@/components/ui/Logo';
import { useMenuRecolhido } from '@/hooks/useMenuRecolhido';
import { ESTILO_ITEM_DO_MENU } from '@/lib/estilos';
import { GRUPOS_DO_MENU, NOVO_LANCAMENTO, type ItemMenu } from './itensDoMenu';
import { RotuloDoMenu } from './RotuloDoMenu';

type Props = { itensExtras: ItemMenu[]; usuario: (recolhido: boolean) => ReactNode };

/** Só a partir de md; no celular, quem navega é a BarraInferior. */
export function MenuLateral({ itensExtras, usuario }: Props) {
  const { recolhido, alternar } = useMenuRecolhido();

  return (
    <nav
      aria-label="Menu principal"
      className={`relative z-30 hidden shrink-0 flex-col gap-4 border-r border-menu-borda bg-menu px-3.5 py-4 text-menu-texto md:flex ${
        recolhido ? 'w-18.5' : 'w-61'
      }`}
    >
      <div className="flex h-10 shrink-0 items-center px-1">
        {recolhido ? <AnelDaMarca className="size-9" /> : <Logo variante="clara" />}
      </div>

      <Link
        to={NOVO_LANCAMENTO}
        className="group/item flex min-h-11 shrink-0 items-center gap-3 rounded-xl bg-destaque px-3 text-sm font-bold text-destaque-texto hover:bg-destaque-claro focus-visible:outline-destaque"
      >
        <IconeAdicionar />
        <RotuloDoMenu recolhido={recolhido}>Novo lançamento</RotuloDoMenu>
      </Link>

      {/* A folga lateral deixa espaço para o contorno do foco, que a rolagem cortaria */}
      <div
        className="relative -mx-1.5 flex min-h-0 flex-1 flex-col gap-4 overflow-y-auto px-1.5 py-1"
        onScroll={({ currentTarget }) =>
          currentTarget.style.setProperty('--rolagem', `${currentTarget.scrollTop}px`)
        }
      >
        {GRUPOS_DO_MENU.map(({ nome, itens }) => (
          <Grupo key={nome} nome={nome} itens={itens} recolhido={recolhido} />
        ))}
      </div>

      <div className="shrink-0 space-y-1 border-t border-menu-borda pt-3">
        {itensExtras.map((item) => (
          <Item key={item.para} item={item} recolhido={recolhido} />
        ))}
        {usuario(recolhido)}
        <button type="button" onClick={alternar} className={ESTILO_ITEM_DO_MENU}>
          {recolhido ? <IconeExpandirMenu /> : <IconeRecolherMenu />}
          <RotuloDoMenu recolhido={recolhido}>
            {recolhido ? 'Expandir menu' : 'Recolher menu'}
          </RotuloDoMenu>
        </button>
      </div>
    </nav>
  );
}

type PropsGrupo = { nome: string; itens: ItemMenu[]; recolhido: boolean };

function Grupo({ nome, itens, recolhido }: PropsGrupo) {
  const id = useId();
  return (
    <div>
      <p id={id} className={recolhido ? 'sr-only' : 'px-3 pb-1 text-xs font-semibold'}>
        {nome}
      </p>
      <ul aria-labelledby={id} className="space-y-1">
        {itens.map((item) => (
          <li key={item.para}>
            <Item item={item} recolhido={recolhido} />
          </li>
        ))}
      </ul>
    </div>
  );
}

function Item({ item, recolhido }: { item: ItemMenu; recolhido: boolean }) {
  const { para, rotulo, Icone } = item;
  return (
    <NavLink
      to={para}
      end={para === '/'}
      className={({ isActive }) =>
        `${ESTILO_ITEM_DO_MENU} ${isActive ? 'bg-menu-ativo text-white' : ''}`
      }
    >
      <Icone />
      <RotuloDoMenu recolhido={recolhido}>{rotulo}</RotuloDoMenu>
    </NavLink>
  );
}
