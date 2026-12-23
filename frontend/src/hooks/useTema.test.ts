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
async function abrirPagina(caminho = '/') {
  vi.resetModules();
  const { useAplicarTema, useTema } = await import('@/hooks/useTema');
  return renderHook(() => {
    useAplicarTema(caminho);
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

afterEach(() => window.history.replaceState(null, '', '/'));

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

describe('tema por horário', () => {
  const as = (hora: number, minuto = 0) => new Date(2026, 11, 22, hora, minuto);
  const passar = (minutos: number) => act(() => vi.advanceTimersByTime(minutos * 60_000));

  function voltarParaAPagina() {
    act(() => void document.dispatchEvent(new Event('visibilitychange')));
  }

  async function abrirComHorario(agora: Date) {
    vi.setSystemTime(agora);
    localStorage.setItem(CHAVE, 'horario');
    return abrirPagina();
  }

  beforeEach(() => void vi.useFakeTimers());
  afterEach(() => void vi.useRealTimers());

  it.each([
    [0, 0, 'escuro'],
    [5, 59, 'escuro'],
    [6, 0, 'claro'],
    [17, 59, 'claro'],
    [18, 0, 'escuro'],
  ])('às %i:%i fica %s', async (hora, minuto, esperado) => {
    const { temaDoHorario } = await import('@/lib/tema');
    expect(temaDoHorario(as(hora, minuto))).toBe(esperado);
  });

  it('com o app aberto, troca às 18h e de novo às 6h', async () => {
    const pagina = await abrirComHorario(as(17, 59));
    expect(estadoDaPagina()).toEqual(PAGINA_CLARA);

    passar(1);
    expect(estadoDaPagina()).toEqual(PAGINA_ESCURA);

    passar(12 * 60 - 1);
    expect(estadoDaPagina()).toEqual(PAGINA_ESCURA);
    passar(1);
    expect(estadoDaPagina()).toEqual(PAGINA_CLARA);
    expect(pagina.current.tema).toBe('horario');
  });

  it('de madrugada, a próxima troca é às 6h do mesmo dia', async () => {
    await abrirComHorario(as(2));
    passar(4 * 60);
    expect(estadoDaPagina()).toEqual(PAGINA_CLARA);
  });

  it('ao voltar do segundo plano, confere a hora e agenda a próxima troca', async () => {
    await abrirComHorario(as(17));
    vi.setSystemTime(as(20)); // o relógio andou, mas o temporizador ficou pausado
    expect(estadoDaPagina()).toEqual(PAGINA_CLARA);

    voltarParaAPagina();
    expect(estadoDaPagina()).toEqual(PAGINA_ESCURA);

    passar(10 * 60);
    expect(estadoDaPagina()).toEqual(PAGINA_CLARA);
  });

  it('mantém um temporizador só, e nenhum depois de escolher outro tema', async () => {
    const pagina = await abrirComHorario(as(17));
    voltarParaAPagina();
    expect(vi.getTimerCount()).toBe(1);

    act(() => pagina.current.escolherTema('claro'));
    expect(vi.getTimerCount()).toBe(0);
    passar(2 * 60);
    expect(estadoDaPagina()).toEqual(PAGINA_CLARA);
  });

  it('escolher Horário vale na hora, ignora o sistema e fica salvo', async () => {
    vi.setSystemTime(as(20));
    const pagina = await abrirPagina();
    act(() => pagina.current.escolherTema('horario'));
    expect(estadoDaPagina()).toEqual(PAGINA_ESCURA);

    act(() => avisarSistema(true));
    act(() => avisarSistema(false));
    expect(estadoDaPagina()).toEqual(PAGINA_ESCURA);

    const recarregada = await abrirPagina();
    expect(recarregada.current.tema).toBe('horario');
  });

  it('Sistema ignora a hora', async () => {
    vi.setSystemTime(as(17, 59));
    await abrirPagina();
    passar(60);
    voltarParaAPagina();
    expect(estadoDaPagina()).toEqual(PAGINA_CLARA);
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

  it.each([
    { hora: 5, minuto: 59, esperado: PAGINA_ESCURA },
    { hora: 6, minuto: 0, esperado: PAGINA_CLARA },
    { hora: 17, minuto: 59, esperado: PAGINA_CLARA },
    { hora: 18, minuto: 0, esperado: PAGINA_ESCURA },
  ])(
    'em Horário, deixa a página igual ao hook às $hora:$minuto',
    async ({ hora, minuto, esperado }) => {
      vi.useFakeTimers({ now: new Date(2026, 11, 22, hora, minuto), toFake: ['Date'] });
      localStorage.setItem(CHAVE, 'horario');
      sistemaFalso(esperado === PAGINA_CLARA); // o contrário do esperado: a hora é que manda

      new Function(script)();
      expect(estadoDaPagina()).toEqual(esperado);

      limparPagina();
      await abrirPagina();
      expect(estadoDaPagina()).toEqual(esperado);
      vi.useRealTimers();
    },
  );

  it.each([
    { caminho: '/login', esperado: PAGINA_CLARA },
    { caminho: '/cadastro', esperado: PAGINA_CLARA },
    { caminho: '/login/', esperado: PAGINA_CLARA },
    { caminho: '/Login', esperado: PAGINA_CLARA },
    { caminho: '/', esperado: PAGINA_ESCURA },
    { caminho: '/trocar-senha', esperado: PAGINA_ESCURA },
    { caminho: '/aguardando-aprovacao', esperado: PAGINA_ESCURA },
    { caminho: '/acesso-recusado', esperado: PAGINA_ESCURA },
  ])('em $caminho, com o escuro escolhido, deixa a página igual ao hook', async (caso) => {
    localStorage.setItem(CHAVE, 'escuro');
    window.history.replaceState(null, '', caso.caminho);

    new Function(script)();
    expect(estadoDaPagina()).toEqual(caso.esperado);

    limparPagina();
    await abrirPagina(caso.caminho);
    expect(estadoDaPagina()).toEqual(caso.esperado);
  });

  it('não quebra com o localStorage bloqueado', () => {
    bloquearLocalStorage();
    new Function(script)();
    expect(estadoDaPagina()).toEqual(PAGINA_CLARA);
  });
});
