import { z } from 'zod';
import { dataAteHoje, valorPositivo } from '@/lib/esquemasDeCampo';

/** Sem as perguntas do saldo: ele só muda quando a fatura é paga (ADR 0027). */
export const esquemaConfirmarNoCartao = z.object({
  valor: valorPositivo,
  data: dataAteHoje,
  cartaoId: z.string().min(1, { error: 'Escolha o cartão.' }),
});

export type FormConfirmarNoCartao = z.infer<typeof esquemaConfirmarNoCartao>;
