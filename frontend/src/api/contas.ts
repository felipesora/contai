import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaData, esquemaValor } from '@/api/esquemas';
import { ROTAS_CONTAS } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';

export const TIPOS_CONTA = ['CORRENTE', 'POUPANCA', 'DINHEIRO', 'INVESTIMENTO'] as const;

export const esquemaConta = z.object({
  id: z.string(),
  nome: z.string(),
  tipo: z.enum(TIPOS_CONTA),
  instituicao: z.string().nullable(),
  produto: z.string().nullable(),
  saldoInformado: esquemaValor,
  dataReferencia: esquemaData,
  arquivada: z.boolean(),
  saldoAtual: esquemaValor,
});

export type Conta = z.infer<typeof esquemaConta>;
export type TipoConta = Conta['tipo'];

export async function listarContas() {
  return validarResposta(z.array(esquemaConta), await api<unknown>(ROTAS_CONTAS.contas));
}
