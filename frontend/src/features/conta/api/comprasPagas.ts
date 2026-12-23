import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaData, esquemaMes, esquemaValor } from '@/api/esquemas';
import { ROTAS_CARTOES } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import type { Mes } from '@/lib/mes';

/** Uma parcela paga no mês, pela data do pagamento da fatura. */
export const esquemaCompraPaga = z.object({
  compraId: z.string(),
  cartao: z.object({ id: z.string(), nome: z.string() }),
  mesFatura: esquemaMes,
  tipo: z.enum(['COMPRA', 'ESTORNO']),
  /** A da compra, que pode ser de outro mês. */
  data: esquemaData,
  dataPagamento: esquemaData,
  descricao: z.string().nullable(),
  parcela: z.number().int(),
  parcelas: z.number().int(),
  /** As da compra original que vieram antes das do app: só para mostrar (ADR 0027). */
  parcelasAnteriores: z.number().int(),
  /** O da parcela, com sinal: o estorno é positivo. */
  valor: esquemaValor,
  /** A que pagou a fatura. */
  conta: z.object({ id: z.string(), nome: z.string(), arquivada: z.boolean() }),
  categoria: z.object({ id: z.string(), nome: z.string() }).nullable(),
});

export type CompraPaga = z.infer<typeof esquemaCompraPaga>;

export async function listarComprasPagas(mes: Mes) {
  return validarResposta(
    z.array(esquemaCompraPaga),
    await api<unknown>(ROTAS_CARTOES.comprasPagas(mes)),
  );
}
