import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaMes, esquemaValor } from '@/api/esquemas';
import { ROTAS_PAINEL } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';

const esquemaFaturaPrevista = z.object({
  cartaoId: z.string(),
  /** O da fatura atual do cartão. */
  mesReferencia: esquemaMes,
  /** Com o sinal das compras: negativo é o que a pessoa deve. */
  totalPrevisto: esquemaValor,
  /** Só as ainda não confirmadas: as confirmadas já são compras da fatura. */
  totalDasRecorrencias: esquemaValor,
  quantidadeDeRecorrencias: z.number().int(),
});

export type FaturaPrevista = z.infer<typeof esquemaFaturaPrevista>;

/** Uma por cartão ativo. O cartão com a fatura atual já paga ou quitada não vem (ADR 0028). */
export async function listarFaturasPrevistas() {
  return validarResposta(
    z.array(esquemaFaturaPrevista),
    await api<unknown>(ROTAS_PAINEL.faturasPrevistas),
  );
}
