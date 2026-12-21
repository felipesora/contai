export const TEMAS = ['claro', 'escuro', 'sistema'] as const;
/** O que a pessoa escolheu. */
export type Tema = (typeof TEMAS)[number];
/** O que aparece na tela: "sistema" já resolvido. */
export type TemaVisivel = Exclude<Tema, 'sistema'>;

export const CHAVE_DO_TEMA = 'contai.tema';

// Claro, e não "sistema", enquanto não houver tela para trocar: ninguém cai no escuro sem poder sair (issue #223).
const TEMA_PADRAO: Tema = 'claro';

const COR_DA_BARRA: Record<TemaVisivel, string> = { claro: '#0f4c5c', escuro: '#0c1518' };

const ouvintes = new Set<() => void>();
let escolhido = lerDoNavegador();

function lerDoNavegador(): Tema {
  try {
    const salvo = localStorage.getItem(CHAVE_DO_TEMA);
    return TEMAS.find((tema) => tema === salvo) ?? TEMA_PADRAO;
  } catch {
    return TEMA_PADRAO;
  }
}

// O jsdom dos testes não tem matchMedia
function preferenciaDoSistema(): MediaQueryList | undefined {
  return window.matchMedia?.('(prefers-color-scheme: dark)');
}

export function temaEscolhido(): Tema {
  return escolhido;
}

export function temaVisivel(): TemaVisivel {
  if (escolhido !== 'sistema') return escolhido;
  return preferenciaDoSistema()?.matches ? 'escuro' : 'claro';
}

/** Se o navegador não deixar salvar (modo restrito, armazenamento cheio), a escolha vale até recarregar. */
export function escolherTema(tema: Tema) {
  escolhido = tema;
  try {
    localStorage.setItem(CHAVE_DO_TEMA, tema);
  } catch {
    // Sem salvar, a escolha continua valendo em memória
  }
  ouvintes.forEach((avisar) => avisar());
}

/** Avisa quando a escolha ou a preferência do sistema muda. Devolve a função que cancela. */
export function assinarTema(avisar: () => void) {
  const sistema = preferenciaDoSistema();
  ouvintes.add(avisar);
  sistema?.addEventListener('change', avisar);
  return () => {
    ouvintes.delete(avisar);
    sistema?.removeEventListener('change', avisar);
  };
}

/** O script do index.html faz o mesmo antes da primeira pintura. */
export function aplicarTema(tema: TemaVisivel) {
  const raiz = document.documentElement;
  raiz.classList.toggle('escuro', tema === 'escuro');
  raiz.style.colorScheme = tema === 'escuro' ? 'dark' : 'light';
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', COR_DA_BARRA[tema]);
}
