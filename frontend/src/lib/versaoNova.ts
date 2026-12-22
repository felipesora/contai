/*
 * Depois de um deploy, os arquivos das telas mudam de nome. Quem estava com o app aberto pede um que não existe
 * mais, e o Vite avisa com `vite:preloadError`. O index.html nunca fica em cache: recarregar traz a versão nova.
 */

export const CHAVE_DA_RECARGA = 'contai.recarregouEm';
const INTERVALO_MINIMO_MS = 10_000;

const errosDeCarregamento = new WeakSet<object>();
let recarregando = false;

/** Verdadeiro para a falha ao baixar uma tela; falso para um erro do próprio código dela. */
export function ehErroDeCarregamento(erro: unknown) {
  return typeof erro === 'object' && erro !== null && errosDeCarregamento.has(erro);
}

export function estaRecarregando() {
  return recarregando;
}

/** Recarrega quando uma tela não existe mais no servidor. Devolve a função que cancela. */
export function ouvirVersaoNova(recarregar: () => void = () => window.location.reload()) {
  function aoFalhar(evento: VitePreloadErrorEvent) {
    // O Vite relança este mesmo erro, e é ele que chega ao ErroDeTela
    errosDeCarregamento.add(evento.payload);
    if (recarregando || !podeRecarregar()) return;
    recarregando = true;
    recarregar();
  }

  window.addEventListener('vite:preloadError', aoFalhar);
  return () => {
    window.removeEventListener('vite:preloadError', aoFalhar);
    recarregando = false;
  };
}

function podeRecarregar() {
  // Sem internet, recarregar trocaria o app pela página de erro do navegador
  if (!navigator.onLine) return false;
  try {
    const ultima = Number(sessionStorage.getItem(CHAVE_DA_RECARGA));
    if (Date.now() - ultima < INTERVALO_MINIMO_MS) return false;
    sessionStorage.setItem(CHAVE_DA_RECARGA, String(Date.now()));
    return true;
  } catch {
    // Sem conseguir lembrar da última recarga, não há como evitar o laço
    return false;
  }
}
