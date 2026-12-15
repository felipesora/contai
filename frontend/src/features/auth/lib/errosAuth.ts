import { ApiError } from '@/api/client';
import { mensagemErro } from '@/lib/errosApi';

export function mensagemErroEntrar(erro: unknown): string {
  if (erro instanceof ApiError) {
    if (erro.status === 401) return 'E-mail ou senha inválidos.';
    if (erro.status === 403) return 'Acesso bloqueado.';
  }
  return mensagemErro(erro);
}
