import { z } from 'zod';
import { esquemaData } from '@/api/esquemas';
import { SITUACOES_DA_CARTEIRA, type SituacaoDaCarteira } from '@/features/painel/lib/carteira';

/** Só o dia e a situação: nome de conta e valor não ficam no navegador. */
const esquemaFechamento = z.object({
  dia: esquemaData,
  situacao: z.enum(SITUACOES_DA_CARTEIRA),
});

export type Fechamento = { dia: string; situacao: SituacaoDaCarteira };

// O id na chave separa duas pessoas que usam o mesmo navegador
const chaveDoFechamento = (usuarioId: string) => `contai.carteira-fechada.${usuarioId}`;
const chaveDasBoasVindas = (usuarioId: string) => `contai.carteira-boas-vindas.${usuarioId}`;

/** O que o navegador não deixou salvar. Fica fora do componente para valer até recarregar, e não só até sair do painel. */
const naoSalvos = new Map<string, string>();

/** Undefined quando o navegador não deixa ler, e null quando não há nada salvo. */
function ler(chave: string): string | null | undefined {
  const naoSalvo = naoSalvos.get(chave);
  if (naoSalvo !== undefined) return naoSalvo;
  try {
    return localStorage.getItem(chave);
  } catch {
    return undefined;
  }
}

function salvar(chave: string, valor: string) {
  try {
    localStorage.setItem(chave, valor);
    naoSalvos.delete(chave);
  } catch {
    naoSalvos.set(chave, valor);
  }
}

/** O que não dá para ler ou não é válido conta como "não fechou". */
export function lerFechamento(usuarioId: string): Fechamento | null {
  try {
    const salvo: unknown = JSON.parse(ler(chaveDoFechamento(usuarioId)) ?? 'null');
    return esquemaFechamento.safeParse(salvo).data ?? null;
  } catch {
    return null;
  }
}

export function salvarFechamento(usuarioId: string, { dia, situacao }: Fechamento) {
  salvar(chaveDoFechamento(usuarioId), JSON.stringify({ dia, situacao }));
}

/** Se não der para ler, conta como vista: melhor do que dar as boas-vindas toda vez. */
export function viuBoasVindas(usuarioId: string): boolean {
  return ler(chaveDasBoasVindas(usuarioId)) !== null;
}

export function marcarBoasVindas(usuarioId: string) {
  salvar(chaveDasBoasVindas(usuarioId), 'sim');
}
