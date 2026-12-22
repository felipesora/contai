import { act, renderHook } from '@testing-library/react';
import html from '../../index.html?raw';

const CHAVE = 'contai.tema';
let avisarSistema: (escuro: boolean) => void;

function sistemaFalso(escuro: boolean) {
  const ouvintes = new Set<() => void>();
  const consulta = {
    matches: escuro,
    addEventListener: (_: string, ouvinte: () => void) => ouvintes.add(ouvinte),
    removeEventListener: (_: string, ouvinte: () => void) => ouvintes.delete(ouvinte),
  };
  vi.stubGlobal('matchMedia', () => consulta);
  avisarSistema = (novo) => {
    consulta.matches = novo;
    ouvintes.forEach((ouvinte) => ouvinte());
  };
}

function bloquearLocalStorage() {
  const negar = () => {
    throw new DOMException('negado', 'SecurityError');
  };
  vi.spyOn(Storage.prototype, 'getItem').mockImplementation(negar);
  vi.spyOn(Storage.prototype, 'setItem').mockImplementation(negar);
}

/** O tema é lido ao carregar o módulo: importar de novo equivale a recarregar a página. */
async function abrirPagina() {
  vi.resetModules();
  const { useAplicarTema, useTema } = await import('@/hooks/useTema');
  return renderHook(() => {
    useAplicarTema();
    return useTema();
  }).result;
}

function estadoDaPagina() {
  const raiz = document.documentElement;
  return {
    escuro: raiz.classList.contains('escuro'),
    colorScheme: raiz.style.colorScheme,
    themeColor: document.querySelector('meta[name="theme-color"]')?.getAttribute('content'),
  };
}

const PAGINA_CLARA = { escuro: false, colorScheme: 'light', themeColor: '#0f4c5c' };
const PAGINA_ESCURA = { escuro: true, colorScheme: 'dark', themeColor: '#0c1518' };

function limparPagina() {
  document.documentElement.removeAttribute('class');
  document.documentElement.removeAttribute('style');
  document.head.innerHTML = '<meta name="theme-color" content="" />';
}

beforeEach(() => {
  localStorage.clear();
  limparPagina();
  sistemaFalso(false);
});

afterEach(() => {
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
});

describe('useTema', () => {
  it('segue o sistema para quem nunca escolheu', async () => {
    sistemaFalso(true);
    const pagina = await abrirPagina();
    expect(pagina.current.tema).toBe('sistema');
    expect(estadoDaPagina()).toEqual(PAGINA_ESCURA);
  });

  it('troca para o escuro na hora e lembra depois de recarregar', async () => {
    const pagina = await abrirPagina();
    act(() => pagina.current.escolherTema('escuro'));
    expect(pagina.current.temaVisivel).toBe('escuro');
    expect(estadoDaPagina()).toEqual(PAGINA_ESCURA);

    const recarregada = await abrirPagina();
    expect(recarregada.current.tema).toBe('escuro');
  });

  it('volta do escuro para o claro', async () => {
    localStorage.setItem(CHAVE, 'escuro');
    const pagina = await abrirPagina();
    act(() => pagina.current.escolherTema('claro'));
    expect(estadoDaPagina()).toEqual(PAGINA_CLARA);
  });

  it('em "sistema", acompanha o sistema quando ele muda', async () => {
    localStorage.setItem(CHAVE, 'sistema');
    const pagina = await abrirPagina();
    expect(pagina.current.temaVisivel).toBe('claro');

    act(() => avisarSistema(true));
    expect(pagina.current.tema).toBe('sistema');
    expect(estadoDaPagina()).toEqual(PAGINA_ESCURA);
  });

  it('com o claro escolhido, ignora a mudança do sistema', async () => {
    localStorage.setItem(CHAVE, 'claro');
    const pagina = await abrirPagina();
    act(() => avisarSistema(true));
    expect(pagina.current.temaVisivel).toBe('claro');
  });

  it('com o localStorage bloqueado, segue o sistema e ainda deixa trocar', async () => {
    bloquearLocalStorage();
    const pagina = await abrirPagina();
    expect(pagina.current.tema).toBe('sistema');
    act(() => pagina.current.escolherTema('escuro'));
    expect(estadoDaPagina()).toEqual(PAGINA_ESCURA);
  });
});

describe('script do index.html', () => {
  const script = /<script>([\s\S]*?)<\/script>/.exec(html)![1];

  it.each([
    { salvo: null, sistemaEscuro: true, esperado: PAGINA_ESCURA },
    { salvo: null, sistemaEscuro: false, esperado: PAGINA_CLARA },
    { salvo: 'claro', sistemaEscuro: true, esperado: PAGINA_CLARA },
    { salvo: 'escuro', sistemaEscuro: false, esperado: PAGINA_ESCURA },
    { salvo: 'sistema', sistemaEscuro: true, esperado: PAGINA_ESCURA },
    { salvo: 'sistema', sistemaEscuro: false, esperado: PAGINA_CLARA },
    { salvo: 'valor-invalido', sistemaEscuro: true, esperado: PAGINA_ESCURA },
  ])(
    'deixa a página igual ao hook: $salvo, sistema escuro $sistemaEscuro',
    async ({ salvo, sistemaEscuro, esperado }) => {
      if (salvo) localStorage.setItem(CHAVE, salvo);
      sistemaFalso(sistemaEscuro);

      new Function(script)();
      expect(estadoDaPagina()).toEqual(esperado);

      limparPagina();
      await abrirPagina();
      expect(estadoDaPagina()).toEqual(esperado);
    },
  );

  it('não quebra com o localStorage bloqueado', () => {
    bloquearLocalStorage();
    new Function(script)();
    expect(estadoDaPagina()).toEqual(PAGINA_CLARA);
  });
});
