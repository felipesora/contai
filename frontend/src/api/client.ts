/** Formato padrão de erro do backend (ErroResponse.java). */
export type CampoErro = { campo: string; mensagem: string };
export type ErroResponse = {
  status: number;
  erro: string;
  mensagem: string;
  campos?: CampoErro[];
};

/** Erro de chamada à API. status 0 = não conseguiu conectar (backend fora do ar). */
export class ApiError extends Error {
  readonly status: number;
  readonly corpo?: ErroResponse;

  constructor(status: number, corpo?: ErroResponse) {
    super(corpo?.mensagem ?? `Erro ${status} ao chamar a API`);
    this.name = 'ApiError';
    this.status = status;
    this.corpo = corpo;
  }
}

/**
 * Ponto único de acesso ao backend. Envia o cookie de sessão e
 * converte respostas de erro em ApiError.
 */
export async function api<T>(caminho: string, init?: RequestInit): Promise<T> {
  let resp: Response;
  try {
    resp = await fetch(caminho, {
      ...init,
      credentials: 'include',
      headers: { 'Content-Type': 'application/json', ...init?.headers },
    });
  } catch {
    throw new ApiError(0, {
      status: 0,
      erro: 'Rede',
      mensagem: 'Não foi possível conectar à API',
    });
  }

  if (!resp.ok) {
    // Nem todo erro vem em JSON (ex.: 502 do proxy), então o parse pode falhar.
    const corpo = (await resp.json().catch(() => undefined)) as ErroResponse | undefined;
    throw new ApiError(resp.status, corpo);
  }

  if (resp.status === 204) return undefined as T;
  return (await resp.json()) as T;
}
