import { useState, type ChangeEvent } from 'react';
import type { Categoria } from '@/api/categorias';
import { mensagemErro } from '@/lib/errosApi';
import { opcoesDeCategoriaDoLancamento } from '@/lib/opcoesDeCategoria';

type Props = {
  id?: string;
  /** O item da linha, para o leitor de tela. */
  titulo: string;
  tipo: 'RECEITA' | 'DESPESA';
  atual: { id: string; nome: string } | null;
  /** As ativas. */
  categorias: Categoria[];
  /** A mutação que grava a troca; null tira a categoria. */
  trocar: {
    mutate: (categoriaId: string | null, opcoes?: { onSettled?: () => void }) => void;
    isPending: boolean;
    error: Error | null;
  };
  aoEscolher?: () => void;
  aoTerminar?: () => void;
  /** Para quem abre o seletor só ao clicar: foca ao aparecer e avisa quando a pessoa sai sem escolher. */
  autoFocus?: boolean;
  aoSair?: () => void;
};

/** Escolher já salva. Enquanto salva, só este campo fica desativado; se der erro, volta para a anterior. */
export function SeletorCategoria({
  id,
  titulo,
  tipo,
  atual,
  categorias,
  trocar,
  aoEscolher,
  aoTerminar,
  autoFocus,
  aoSair,
}: Props) {
  const [escolhida, setEscolhida] = useState('');
  // Enquanto salva, mostra a escolhida; fora disso, sempre a do item, e é assim que o erro desfaz
  const valor = trocar.isPending ? escolhida : (atual?.id ?? '');
  const opcoes = opcoesDeCategoriaDoLancamento(tipo, categorias, atual);

  function escolher(evento: ChangeEvent<HTMLSelectElement>) {
    const nova = evento.target.value;
    setEscolhida(nova);
    aoEscolher?.();
    trocar.mutate(nova || null, { onSettled: aoTerminar });
  }

  return (
    <div className="mt-1 space-y-1">
      {/* text-base (16px) no celular: abaixo disso o Safari do iPhone dá zoom ao focar o campo */}
      <select
        id={id}
        aria-label={`Categoria de ${titulo}`}
        value={valor}
        disabled={trocar.isPending}
        onChange={escolher}
        autoFocus={autoFocus}
        onBlur={aoSair}
        onKeyDown={(e) => e.key === 'Escape' && aoSair?.()}
        className="h-11 max-w-full rounded-campo border border-borda bg-superficie px-2 text-base text-texto focus:border-marca focus:ring-3 focus:ring-marca/15 focus:outline-none disabled:cursor-wait disabled:opacity-70 sm:text-sm"
      >
        {opcoes.map((opcao) => (
          <option key={opcao.valor} value={opcao.valor}>
            {opcao.rotulo}
          </option>
        ))}
      </select>
      {trocar.error && (
        <p role="alert" className="text-sm text-erro">
          Não foi possível trocar a categoria: {mensagemErro(trocar.error)}
        </p>
      )}
    </div>
  );
}
