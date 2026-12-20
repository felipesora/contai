import { z } from 'zod';
import type { Mes } from '@/lib/mes';
import { TIPOS_REGRA } from '@/lib/regraDeData';

/** Dinheiro chega como string decimal ("4100.00", "-350.00"), nunca como número. */
export const esquemaValor = z.string().regex(/^-?\d+\.\d{2}$/);

/** Data como a API manda: "2026-12-15". */
export const esquemaData = z.string().regex(/^\d{4}-\d{2}-\d{2}$/);

/** Mês como a API manda: "2027-01". */
export const esquemaMes = z
  .string()
  .regex(/^\d{4}-\d{2}$/)
  .transform((mes) => mes as Mes);

/** Em que dia algo cai (ADR 0025). */
export const esquemaRegra = z.object({
  tipo: z.enum(TIPOS_REGRA),
  /** Null no último dia do mês. */
  numero: z.number().int().nullable(),
});
