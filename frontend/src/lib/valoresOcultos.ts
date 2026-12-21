const CHAVE = 'contai.valores-ocultos';

const ouvintes = new Set<() => void>();
let ocultos = lerDoNavegador();

function lerDoNavegador() {
  try {
    return localStorage.getItem(CHAVE) === 'sim';
  } catch {
    return false;
  }
}

/** Se os valores em dinheiro estão escondidos. Num componente, use o `useValoresOcultos`. */
export function valoresOcultos(): boolean {
  return ocultos;
}

/** Se o navegador não deixar salvar, a escolha vale até recarregar. */
export function ocultarValores(ocultar: boolean) {
  ocultos = ocultar;
  try {
    localStorage.setItem(CHAVE, ocultar ? 'sim' : 'nao');
  } catch {
    // Sem salvar, a escolha continua valendo em memória
  }
  ouvintes.forEach((avisar) => avisar());
}

export function assinarValoresOcultos(avisar: () => void) {
  ouvintes.add(avisar);
  return () => {
    ouvintes.delete(avisar);
  };
}
