import type { Cartao } from '@/api/cartoes';

type CartaoAtual = { id: string; nome: string; arquivado: boolean };

/**
 * Opções de cartão: os ativos e o atual, mesmo arquivado ou antes de a lista chegar. Sem ele, o select abriria em outro
 * cartão, e salvar trocaria sem a pessoa perceber. Sem atual, a primeira opção pede a escolha.
 */
export function opcoesDeCartao(ativos: Cartao[] | undefined, atual: CartaoAtual | null) {
  const opcoes = (ativos ?? []).map((c) => ({ valor: c.id, rotulo: c.nome }));
  if (!atual) return [{ valor: '', rotulo: 'Escolha o cartão' }, ...opcoes];
  if (opcoes.some((o) => o.valor === atual.id)) return opcoes;
  const rotulo = atual.arquivado ? `${atual.nome} (arquivado)` : atual.nome;
  return [{ valor: atual.id, rotulo }, ...opcoes];
}
