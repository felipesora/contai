import { api, ApiError } from './client';

function respostaJson(status: number, corpo: unknown) {
  return new Response(JSON.stringify(corpo), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

afterEach(() => vi.restoreAllMocks());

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
