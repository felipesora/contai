import { z } from 'zod';

/** Dinheiro chega como string decimal ("4100.00", "-350.00"), nunca como número. */
export const esquemaValor = z.string().regex(/^-?\d+\.\d{2}$/);

/** Data como a API manda: "2026-12-15". */
export const esquemaData = z.string().regex(/^\d{4}-\d{2}-\d{2}$/);
