export const TEMAS = ['claro', 'escuro', 'sistema', 'horario'] as const;
/** O que a pessoa escolheu. */
export type Tema = (typeof TEMAS)[number];
/** O que aparece na tela: "sistema" e "horario" já resolvidos. */
export type TemaVisivel = Exclude<Tema, 'sistema' | 'horario'>;

export const CHAVE_DO_TEMA = 'contai.tema';

const TEMA_PADRAO: Tema = 'sistema';

// O script do index.html repete estas horas
const INICIO_DO_DIA = 6;
const INICIO_DA_NOITE = 18;

const COR_DA_BARRA: Record<TemaVisivel, string> = { claro: '#0f4c5c', escuro: '#0c1518' };

// Login e cadastro ficam sempre claros. O script do index.html repete esta regra
const TELAS_SEMPRE_CLARAS = /^\/(login|cadastro)\/*$/i;

export function telaSempreClara(caminho: string): boolean {
  return TELAS_SEMPRE_CLARAS.test(caminho);
}

const ouvintes = new Set<() => void>();
let escolhido = lerDoNavegador();
let trocaAgendada: ReturnType<typeof setTimeout> | undefined;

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
  if (escolhido === 'horario') return temaDoHorario(new Date());
  if (escolhido !== 'sistema') return escolhido;
  return preferenciaDoSistema()?.matches ? 'escuro' : 'claro';
}

export function temaDoHorario(agora: Date): TemaVisivel {
  const hora = agora.getHours();
  return hora >= INICIO_DO_DIA && hora < INICIO_DA_NOITE ? 'claro' : 'escuro';
}

function proximaTroca(agora: Date) {
  const amanha = agora.getHours() >= INICIO_DA_NOITE ? 1 : 0;
  const horaDaTroca = temaDoHorario(agora) === 'claro' ? INICIO_DA_NOITE : INICIO_DO_DIA;
  return new Date(agora.getFullYear(), agora.getMonth(), agora.getDate() + amanha, horaDaTroca);
}

/** Um temporizador só para todos os ouvintes, e só com "horario" escolhido. */
function agendarTroca() {
  clearTimeout(trocaAgendada);
  trocaAgendada = undefined;
  if (escolhido !== 'horario' || ouvintes.size === 0) return;
  const agora = new Date();
  trocaAgendada = setTimeout(avisarTodos, proximaTroca(agora).getTime() - agora.getTime());
}

function avisarTodos() {
  agendarTroca();
  ouvintes.forEach((avisar) => avisar());
}

// Com o celular bloqueado ou o app em segundo plano, o navegador pausa o temporizador
function aoMudarVisibilidade() {
  if (document.visibilityState === 'visible') avisarTodos();
}

/** Se o navegador não deixar salvar (modo restrito, armazenamento cheio), a escolha vale até recarregar. */
export function escolherTema(tema: Tema) {
  escolhido = tema;
  try {
    localStorage.setItem(CHAVE_DO_TEMA, tema);
  } catch {
    // Sem salvar, a escolha continua valendo em memória
  }
  avisarTodos();
}

/** Avisa quando a escolha ou a preferência do sistema muda, ou quando chega a hora de trocar. Devolve a função que cancela. */
export function assinarTema(avisar: () => void) {
  const sistema = preferenciaDoSistema();
  ouvintes.add(avisar);
  if (ouvintes.size === 1) {
    document.addEventListener('visibilitychange', aoMudarVisibilidade);
    agendarTroca();
  }
  sistema?.addEventListener('change', avisar);
  return () => {
    ouvintes.delete(avisar);
    if (ouvintes.size === 0) {
      document.removeEventListener('visibilitychange', aoMudarVisibilidade);
      agendarTroca();
    }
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
