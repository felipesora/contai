import { useEffect, useId, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { RotuloDoMenu } from '@/components/layout/RotuloDoMenu';
import { IconePessoa } from '@/components/ui/Icones';
import { useSessao } from '@/features/auth/hooks/useSessao';
import { TELAS } from '@/features/auth/lib/sessao';
import { ESTILO_ITEM_DO_MENU } from '@/lib/estilos';
import { BotaoSair } from './BotaoSair';

/**
 * O que é da pessoa, e não do dinheiro, fica num menu no nome dela: "Configurações" e "Sair". Fica no rodapé do menu
 * lateral e abre para cima; no celular, os dois estão na tela "Mais". É um botão que abre e fecha um painel (aria-expanded), sem role="menu": com dois
 * itens, Tab basta, e role="menu" exigiria navegação por setas.
 */
export function UsuarioLogado({ recolhido }: { recolhido: boolean }) {
  const { data: usuario } = useSessao();
  const [aberto, setAberto] = useState(false);
  const caixa = useRef<HTMLDivElement>(null);
  const botao = useRef<HTMLButtonElement>(null);
  const primeiro = useRef<HTMLAnchorElement>(null);
  const idPainel = useId();

  useEffect(() => {
    if (!aberto) return;
    primeiro.current?.focus();
    const cliqueFora = (evento: MouseEvent) => {
      if (!caixa.current?.contains(evento.target as Node)) setAberto(false);
    };
    document.addEventListener('mousedown', cliqueFora);
    return () => document.removeEventListener('mousedown', cliqueFora);
  }, [aberto]);

  const fecharComEsc = (evento: React.KeyboardEvent) => {
    if (evento.key !== 'Escape' || !aberto) return;
    setAberto(false);
    botao.current?.focus();
  };

  return (
    <div ref={caixa} className="relative" onKeyDown={fecharComEsc}>
      <button
        ref={botao}
        type="button"
        aria-expanded={aberto}
        aria-controls={idPainel}
        aria-label={`Menu de ${usuario?.nome ?? 'usuário'}`}
        onClick={() => setAberto((atual) => !atual)}
        className={ESTILO_ITEM_DO_MENU}
      >
        <IconePessoa />
        {usuario && <RotuloDoMenu recolhido={recolhido}>{usuario.nome}</RotuloDoMenu>}
        {!recolhido && (
          <span aria-hidden="true" className="ml-auto">
            ▴
          </span>
        )}
      </button>
      {aberto && (
        <div
          id={idPainel}
          className="absolute bottom-full left-0 z-40 mb-2 w-56 space-y-2 rounded-campo border border-borda bg-superficie p-2 shadow-lg"
        >
          <Link
            ref={primeiro}
            to={TELAS.configuracoes}
            onClick={() => setAberto(false)}
            className="block rounded-md px-3 py-2 text-sm font-medium text-texto hover:bg-fundo"
          >
            Configurações
          </Link>
          <BotaoSair />
        </div>
      )}
    </div>
  );
}
