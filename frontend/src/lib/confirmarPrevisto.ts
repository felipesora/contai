import { z } from 'zod';
import type { PrevistoAConfirmar } from '@/api/previstos';
import { dataAteHoje, valorPositivo } from '@/lib/esquemasDeCampo';

/** No cartão, só importa se ele existe. */
export function textoConfirmar({
  tipo,
  cartao,
}: {
  tipo: PrevistoAConfirmar['tipo'];
  cartao: object | null;
}): string {
  if (cartao) return 'Caiu na fatura';
  return tipo === 'RECEITA' ? 'Recebi' : 'Paguei';
}

/** Sem as perguntas do saldo: ele só muda quando a fatura é paga (ADR 0027). */
export const esquemaConfirmarNoCartao = z.object({
  valor: valorPositivo,
  data: dataAteHoje,
  cartaoId: z.string().min(1, { error: 'Escolha o cartão.' }),
});

export type FormConfirmarNoCartao = z.infer<typeof esquemaConfirmarNoCartao>;
