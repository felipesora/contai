import { ROTAS_AUTH } from './rotas';

export type CampoErro = { campo: string; mensagem: string };
export type ErroResponse = {
  status: number;
  erro: string;
  mensagem: string;
  campos?: CampoErro[];
};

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

// CSRF 
const METODOS_SEGUROS = new Set(['GET', 'HEAD', 'OPTIONS']);

function lerCookie(nome: string): string | undefined {
  const par = document.cookie.split('; ').find((c) => c.startsWith(`${nome}=`));
  return par ? decodeURIComponent(par.slice(nome.length + 1)) : undefined;
}

function headerCsrf(metodo: string): Record<string, string> {
  if (METODOS_SEGUROS.has(metodo.toUpperCase())) return {};
  const token = lerCookie('XSRF-TOKEN');
  return token ? { 'X-XSRF-TOKEN': token } : {};
}

// Envio
async function enviar(caminho: string, init?: RequestInit): Promise<Response> {
  try {
    return await fetch(caminho, {
      ...init,
      credentials: 'include',
      headers: {
        'Content-Type': 'application/json',
        ...headerCsrf(init?.method ?? 'GET'),
        ...init?.headers,
      },
    });
  } catch {
    throw new ApiError(0, {
      status: 0,
      erro: 'Rede',
      mensagem: 'Não foi possível conectar à API',
    });
  }
}

// Renovação da sessão
const ROTAS_SEM_RENOVACAO = new Set<string>([
  ROTAS_AUTH.login,
  ROTAS_AUTH.cadastro,
  ROTAS_AUTH.refresh,
]);

let renovacaoEmAndamento: Promise<boolean> | null = null;

function renovarSessao(): Promise<boolean> {
  renovacaoEmAndamento ??= enviar(ROTAS_AUTH.refresh, { method: 'POST' })
    .then((resp) => resp.ok)
    .catch(() => false)
    .finally(() => {
      renovacaoEmAndamento = null;
    });
  return renovacaoEmAndamento;
}

let aoPerderSessao: () => void = () => {};

export function definirAoPerderSessao(callback: () => void) {
  aoPerderSessao = callback;
}

//API pública
export async function api<T>(caminho: string, init?: RequestInit): Promise<T> {
  let resp = await enviar(caminho, init);

  if (resp.status === 401 && !ROTAS_SEM_RENOVACAO.has(caminho)) {
    if (await renovarSessao()) resp = await enviar(caminho, init);
    if (resp.status === 401) aoPerderSessao();
  }

  if (!resp.ok) {
    const corpo = (await resp.json().catch(() => undefined)) as ErroResponse | undefined;
    throw new ApiError(resp.status, corpo);
  }

  if (resp.status === 204) return undefined as T;
  return (await resp.json()) as T;
}
