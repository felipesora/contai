type Rota = (init?: RequestInit) => Response | Promise<Response>;

export function backendFalso(rotas: Record<string, Rota>) {
  return vi.spyOn(globalThis, 'fetch').mockImplementation(async (url, init) => {
    const rota = rotas[String(url)];
    return rota ? rota(init) : new Response(null, { status: 404 });
  });
}

export function erroJson(status: number, mensagem: string, campos?: unknown[]) {
  return Response.json({ status, erro: 'Erro', mensagem, campos }, { status });
}
