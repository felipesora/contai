import type { z } from 'zod';

export class RespostaInesperadaError extends Error {
  constructor() {
    super('O servidor respondeu num formato inesperado.');
    this.name = 'RespostaInesperadaError';
  }
}

export function validarResposta<T>(esquema: z.ZodType<T>, dados: unknown): T {
  const resultado = esquema.safeParse(dados);
  if (!resultado.success) throw new RespostaInesperadaError();
  return resultado.data;
}
