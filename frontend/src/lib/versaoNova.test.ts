import {
  CHAVE_DA_RECARGA,
  ehErroDeCarregamento,
  estaRecarregando,
  ouvirVersaoNova,
} from './versaoNova';

function falharAoCarregar(erro = new Error('Failed to fetch dynamically imported module')) {
  window.dispatchEvent(Object.assign(new Event('vite:preloadError'), { payload: erro }));
  return erro;
}

let cancelar: () => void;
/** Abre a página de novo: o sessionStorage continua, o resto começa do zero. */
function abrirPagina() {
  cancelar?.();
  const recarregar = vi.fn();
  cancelar = ouvirVersaoNova(recarregar);
  return recarregar;
}

beforeEach(() => {
  vi.useFakeTimers();
  sessionStorage.clear();
});
afterEach(() => {
  cancelar();
  vi.useRealTimers();
  vi.restoreAllMocks();
});

it('recarrega uma vez só, mesmo que várias telas falhem juntas', () => {
  const recarregar = abrirPagina();

  falharAoCarregar();
  falharAoCarregar();

  expect(recarregar).toHaveBeenCalledOnce();
  expect(estaRecarregando()).toBe(true);
});

it('não entra em laço: se falhar logo depois de recarregar, para', () => {
  abrirPagina();
  falharAoCarregar();

  const recarregar = abrirPagina();
  vi.advanceTimersByTime(9_999);
  falharAoCarregar();

  expect(recarregar).not.toHaveBeenCalled();
  expect(estaRecarregando()).toBe(false);
});

it('recarrega de novo no próximo deploy', () => {
  abrirPagina();
  falharAoCarregar();

  const recarregar = abrirPagina();
  vi.advanceTimersByTime(10_000);
  falharAoCarregar();

  expect(recarregar).toHaveBeenCalledOnce();
});

it('sem internet, não recarrega nem gasta a tentativa', () => {
  vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(false);
  const recarregar = abrirPagina();

  falharAoCarregar();

  expect(recarregar).not.toHaveBeenCalled();
  expect(sessionStorage.getItem(CHAVE_DA_RECARGA)).toBeNull();
});

it('sem sessionStorage, não recarrega: não teria como evitar o laço', () => {
  vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
    throw new Error('bloqueado');
  });
  const recarregar = abrirPagina();

  falharAoCarregar();

  expect(recarregar).not.toHaveBeenCalled();
});

it('separa a falha de carregamento dos outros erros', () => {
  abrirPagina();

  expect(ehErroDeCarregamento(falharAoCarregar())).toBe(true);
  expect(ehErroDeCarregamento(new Error('bug na tela'))).toBe(false);
  expect(ehErroDeCarregamento(undefined)).toBe(false);
});
