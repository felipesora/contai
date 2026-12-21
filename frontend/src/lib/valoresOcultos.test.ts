const CHAVE = 'contai.valores-ocultos';

/** A escolha é lida ao carregar o módulo: importar de novo equivale a recarregar a página. */
async function abrirPagina() {
  vi.resetModules();
  const { valoresOcultos, ocultarValores } = await import('@/lib/valoresOcultos');
  const { formatarMoeda, formatarMoedaCurta } = await import('@/lib/formatadores');
  return { valoresOcultos, ocultarValores, formatarMoeda, formatarMoedaCurta };
}

beforeEach(() => localStorage.clear());
afterEach(() => vi.restoreAllMocks());

describe('valoresOcultos', () => {
  it('começa mostrando e lembra a escolha depois de recarregar', async () => {
    const pagina = await abrirPagina();
    expect(pagina.formatarMoeda('-10.50')).toBe('-R$\u00a010,50');
    pagina.ocultarValores(true);
    expect(localStorage.getItem(CHAVE)).toBe('sim');

    const recarregada = await abrirPagina();
    expect(recarregada.valoresOcultos()).toBe(true);
    expect(recarregada.formatarMoeda('-10.50')).toBe('R$ ••••');
    expect(recarregada.formatarMoedaCurta(2000)).toBe('••••');
  });

  it('com o localStorage bloqueado, ainda oculta até recarregar', async () => {
    const negar = () => {
      throw new DOMException('negado', 'SecurityError');
    };
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(negar);
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(negar);
    const pagina = await abrirPagina();
    expect(pagina.valoresOcultos()).toBe(false);
    pagina.ocultarValores(true);
    expect(pagina.formatarMoeda('10.50')).toBe('R$ ••••');
  });
});
