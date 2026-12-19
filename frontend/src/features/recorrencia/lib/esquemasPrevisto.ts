import { z } from 'zod';
import { dataAteHoje, valorPositivo } from '@/lib/esquemasDeCampo';

/** Os mesmos campos do lançamento: confirmar cria uma receita ou despesa comum (ADR 0026). */
export const esquemaConfirmar = z.object({
  valor: valorPositivo,
  data: dataAteHoje,
  contaId: z.string().min(1, { error: 'Escolha a conta.' }),
  // Rádio "sim"/"não": só vale no dia da data de referência da conta
  jaEstavaNoSaldo: z.enum(['sim', 'nao']),
});

export type FormConfirmar = z.infer<typeof esquemaConfirmar>;

/** O backend recusa do mesmo jeito; aqui o erro aparece antes de enviar. Datas ISO se comparam como texto. */
export function esquemaAjustarData({ min, max }: { min: string; max: string }) {
  return z.object({
    data: z
      .string()
      .regex(/^\d{4}-\d{2}-\d{2}$/, { error: 'Informe a data.' })
      .refine((data) => data >= min && data <= max, {
        error: 'A data precisa ficar entre o mês anterior e o seguinte ao do previsto.',
      }),
  });
}

export type FormAjustarData = { data: string };
