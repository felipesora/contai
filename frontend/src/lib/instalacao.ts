/** Como a pessoa instala o app neste aparelho. `menu`: pelo menu do navegador, sem ajuda do app. */
export type FormaDeInstalar = 'instalado' | 'botao' | 'iphone' | 'menu';

// Só Chrome e Edge têm, e os tipos do TypeScript não incluem
interface EventoDeInstalacao extends Event {
  prompt(): Promise<unknown>;
}

const ouvintes = new Set<() => void>();
let convite: EventoDeInstalacao | null = null;

function guardarConvite(novo: EventoDeInstalacao | null) {
  convite = novo;
  ouvintes.forEach((avisar) => avisar());
}

/**
 * O navegador oferece a instalação uma vez, logo que a página abre, antes de a pessoa chegar em Configurações.
 * Por isso é ligado no main.tsx. Devolve a função que cancela.
 */
export function ouvirInstalacao() {
  const aoOferecer = (evento: Event) => {
    evento.preventDefault(); // sem isto, o Chrome do Android mostra o próprio aviso
    guardarConvite(evento as EventoDeInstalacao);
  };
  const aoInstalar = () => guardarConvite(null);

  window.addEventListener('beforeinstallprompt', aoOferecer);
  window.addEventListener('appinstalled', aoInstalar);
  return () => {
    window.removeEventListener('beforeinstallprompt', aoOferecer);
    window.removeEventListener('appinstalled', aoInstalar);
    guardarConvite(null);
  };
}

/** Abre a janela de instalação do navegador. O convite só serve uma vez, aceito ou recusado. */
export async function instalar() {
  const atual = convite;
  guardarConvite(null);
  await atual?.prompt();
}

export function formaDeInstalar(): FormaDeInstalar {
  if (abertoComoApp()) return 'instalado';
  if (convite) return 'botao';
  return ehIphoneOuIpad() ? 'iphone' : 'menu';
}

export function assinarInstalacao(avisar: () => void) {
  const app = modoApp();
  ouvintes.add(avisar);
  app?.addEventListener('change', avisar);
  return () => {
    ouvintes.delete(avisar);
    app?.removeEventListener('change', avisar);
  };
}

// O jsdom dos testes não tem matchMedia
function modoApp(): MediaQueryList | undefined {
  return window.matchMedia?.('(display-mode: standalone)');
}

function abertoComoApp() {
  const noIphone = 'standalone' in navigator && navigator.standalone === true;
  return noIphone || (modoApp()?.matches ?? false);
}

function ehIphoneOuIpad() {
  // O iPad recente se identifica como Mac, mas nenhum Mac tem tela de toque
  const ipadComoMac = /Macintosh/.test(navigator.userAgent) && navigator.maxTouchPoints > 1;
  return /iPhone|iPad|iPod/.test(navigator.userAgent) || ipadComoMac;
}
