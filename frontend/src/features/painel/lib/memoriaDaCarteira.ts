// O id na chave separa duas pessoas que usam o mesmo navegador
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

/** Se não der para ler, conta como vista: melhor do que dar as boas-vindas toda vez. */
export function viuBoasVindas(usuarioId: string): boolean {
  return ler(chaveDasBoasVindas(usuarioId)) !== null;
}

export function marcarBoasVindas(usuarioId: string) {
  salvar(chaveDasBoasVindas(usuarioId), 'sim');
}
