import { useEffect, useId, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { IconePessoa } from '@/components/ui/Icones';
import { useSessao } from '@/features/auth/hooks/useSessao';
import { TELAS } from '@/features/auth/lib/sessao';
import { BotaoSair } from './BotaoSair';

/**
 * O que é da pessoa, e não do dinheiro, fica num menu no nome dela: "Alterar senha" e "Sair". No celular, onde o nome
 * não cabe, o botão é só o ícone. É um botão que abre e fecha um painel (aria-expanded), sem role="menu": com dois
 * itens, Tab basta, e role="menu" exigiria navegação por setas.
 */
export function UsuarioLogado() {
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
        className="flex h-9 items-center gap-2 rounded-campo px-2 text-sm font-medium text-texto-suave hover:bg-fundo hover:text-texto"
      >
        <IconePessoa />
        {usuario && <span className="hidden sm:inline">{usuario.nome}</span>}
        <span aria-hidden="true">▾</span>
      </button>
      {aberto && (
        <div
          id={idPainel}
          className="absolute top-full right-0 z-40 mt-2 w-56 space-y-2 rounded-campo border border-borda bg-superficie p-2 shadow-lg"
        >
          <Link
            ref={primeiro}
            to={TELAS.alterarSenha}
            onClick={() => setAberto(false)}
            className="block rounded-md px-3 py-2 text-sm font-medium text-texto hover:bg-fundo"
          >
            Alterar senha
          </Link>
          <BotaoSair />
        </div>
      )}
    </div>
  );
}
