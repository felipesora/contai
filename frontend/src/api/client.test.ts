import { api, ApiError, definirAoPerderSessao } from './client';
import { ROTAS_AUTH } from './rotas';

function respostaJson(status: number, corpo: unknown) {
  return new Response(JSON.stringify(corpo), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

afterEach(() => {
  vi.restoreAllMocks();
  definirAoPerderSessao(() => {});
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT'; // apaga o cookie
});

describe('api', () => {
  it('devolve o JSON em caso de sucesso', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(respostaJson(200, { ok: true }));
    await expect(api('/api/x')).resolves.toEqual({ ok: true });
  });

  it('converte o ErroResponse do backend em ApiError', async () => {
    const corpo = { status: 404, erro: 'Not Found', mensagem: 'Conta não encontrada' };
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(respostaJson(404, corpo));

    const erro = await api('/api/contas/1').catch((e: unknown) => e);
    expect(erro).toBeInstanceOf(ApiError);
    expect(erro).toMatchObject({ status: 404, message: 'Conta não encontrada', corpo });
  });

  it('aceita erro sem corpo JSON', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response('Bad Gateway', { status: 502 }));
    await expect(api('/api/x')).rejects.toMatchObject({ status: 502 });
  });

  it('usa status 0 quando o backend está fora do ar', async () => {
    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('Failed to fetch'));
    await expect(api('/api/x')).rejects.toMatchObject({
      status: 0,
      message: 'Não foi possível conectar à API',
    });
  });
});

describe('CSRF', () => {
  it('manda X-XSRF-TOKEN em requisição que altera dados', async () => {
    document.cookie = 'XSRF-TOKEN=abc123';
    const fetchMock = vi.spyOn(globalThis, 'fetch').mockResolvedValue(respostaJson(200, {}));

    await api('/api/x', { method: 'POST', body: '{}' });

    const headers = fetchMock.mock.calls[0][1]?.headers as Record<string, string>;
    expect(headers['X-XSRF-TOKEN']).toBe('abc123');
  });

  it('não manda o header em GET', async () => {
    document.cookie = 'XSRF-TOKEN=abc123';
    const fetchMock = vi.spyOn(globalThis, 'fetch').mockResolvedValue(respostaJson(200, {}));

    await api('/api/x');

    const headers = fetchMock.mock.calls[0][1]?.headers as Record<string, string>;
    expect(headers['X-XSRF-TOKEN']).toBeUndefined();
  });
});

describe('renovação da sessão', () => {
  /** Simula o backend: /api/x só responde 200 depois de um refresh bem-sucedido. */
  function simularBackend({ refreshFunciona }: { refreshFunciona: boolean }) {
    let sessaoValida = false;
    return vi.spyOn(globalThis, 'fetch').mockImplementation(async (url) => {
      if (url === ROTAS_AUTH.refresh) {
        // Segura o refresh um pouco, para as chamadas simultâneas chegarem enquanto ele roda.
        await new Promise((r) => setTimeout(r, 10));
        sessaoValida = refreshFunciona;
        return new Response(null, { status: refreshFunciona ? 204 : 401 });
      }
      return sessaoValida
        ? respostaJson(200, { ok: true })
        : respostaJson(401, { status: 401, erro: 'Unauthorized', mensagem: 'Sessão expirada' });
    });
  }

  function chamadasPara(fetchMock: ReturnType<typeof simularBackend>, url: string) {
    return fetchMock.mock.calls.filter(([u]) => u === url).length;
  }

  it('renova a sessão e repete a chamada original', async () => {
    const fetchMock = simularBackend({ refreshFunciona: true });

    await expect(api('/api/x')).resolves.toEqual({ ok: true });
    expect(chamadasPara(fetchMock, ROTAS_AUTH.refresh)).toBe(1);
    expect(chamadasPara(fetchMock, '/api/x')).toBe(2);
  });

  it('chamadas simultâneas esperam o mesmo refresh', async () => {
    const fetchMock = simularBackend({ refreshFunciona: true });

    await Promise.all([api('/api/x'), api('/api/x'), api('/api/x')]);
    expect(chamadasPara(fetchMock, ROTAS_AUTH.refresh)).toBe(1);
  });

  it('avisa que perdeu a sessão quando o refresh falha', async () => {
    simularBackend({ refreshFunciona: false });
    const aoPerder = vi.fn();
    definirAoPerderSessao(aoPerder);

    await expect(api('/api/x')).rejects.toMatchObject({ status: 401 });
    expect(aoPerder).toHaveBeenCalledOnce();
  });

  it('não tenta renovar quando o próprio login responde 401', async () => {
    const fetchMock = simularBackend({ refreshFunciona: true });

    await expect(api(ROTAS_AUTH.login, { method: 'POST', body: '{}' })).rejects.toMatchObject({
      status: 401,
    });
    expect(chamadasPara(fetchMock, ROTAS_AUTH.refresh)).toBe(0);
  });
});
