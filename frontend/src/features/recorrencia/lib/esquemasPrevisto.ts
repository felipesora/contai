import { z } from 'zod';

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
