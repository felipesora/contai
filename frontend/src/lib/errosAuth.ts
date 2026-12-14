import { ApiError } from '@/api/client';

export function mensagemErroEntrar(erro: unknown): string {
  if (erro instanceof ApiError) {
    if (erro.status === 401) return 'E-mail ou senha inválidos.';
    if (erro.status === 403) return 'Acesso bloqueado.';
    if (erro.status === 429) return 'Muitas tentativas. Aguarde um pouco e tente de novo.';
    return erro.message;
  }
  return 'Algo deu errado. Tente de novo.';
}

export function mensagemErro(erro: unknown): string {
  if (erro instanceof ApiError) {
    if (erro.status === 429) return 'Muitas tentativas. Aguarde um pouco e tente de novo.';
    return erro.message;
  }
  return 'Algo deu errado. Tente de novo.';
}
