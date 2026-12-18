import { useState, type ChangeEvent } from 'react';
import type { Categoria } from '@/api/categorias';
import type { LancamentoDoMes } from '@/features/conta/api/contas';
import { useTrocarCategoria } from '@/features/conta/hooks/useContasEscrita';
import { idDoCampoDeCategoria } from '@/features/conta/lib/regrasConta';
import { opcoesDeCategoriaDoLancamento } from '@/lib/opcoesDeCategoria';
import { mensagemErro } from '@/lib/errosApi';

type Props = {
  /** Receita ou despesa de conta ativa. */
  item: LancamentoDoMes;
  titulo: string;
  categorias: Categoria[];
  aoEscolher: () => void;
  aoTerminar: () => void;
};

/** Escolher já salva. Enquanto salva, só este campo fica desativado; se der erro, volta para a anterior. */
export function CategoriaDaLinha({ item, titulo, categorias, aoEscolher, aoTerminar }: Props) {
  const trocar = useTrocarCategoria(item.id);
  const [escolhida, setEscolhida] = useState('');
  const atual = item.categoria?.id ?? '';
  // Enquanto salva, mostra a escolhida; fora disso, sempre a do lançamento, e é assim que o erro desfaz
  const valor = trocar.isPending ? escolhida : atual;
  const tipo = item.tipo === 'RECEITA' ? 'RECEITA' : 'DESPESA';
  const opcoes = opcoesDeCategoriaDoLancamento(tipo, categorias, item.categoria);

  function escolher(evento: ChangeEvent<HTMLSelectElement>) {
    const nova = evento.target.value;
    setEscolhida(nova);
    aoEscolher();
    trocar.mutate(nova || null, { onSettled: aoTerminar });
  }

  return (
    <div className="mt-1 space-y-1">
      {/* text-base (16px) no celular: abaixo disso o Safari do iPhone dá zoom ao focar o campo */}
      <select
        id={idDoCampoDeCategoria(item.id)}
        aria-label={`Categoria de ${titulo}`}
        value={valor}
        disabled={trocar.isPending}
        onChange={escolher}
        className="h-9 max-w-full rounded-campo border border-borda bg-superficie px-2 text-base text-texto focus:border-marca focus:ring-3 focus:ring-marca/15 focus:outline-none disabled:cursor-wait disabled:opacity-70 sm:text-sm"
      >
        {opcoes.map((opcao) => (
          <option key={opcao.valor} value={opcao.valor}>
            {opcao.rotulo}
          </option>
        ))}
      </select>
      {trocar.isError && (
        <p role="alert" className="text-sm text-erro">
          Não foi possível trocar a categoria: {mensagemErro(trocar.error)}
        </p>
      )}
    </div>
  );
}
