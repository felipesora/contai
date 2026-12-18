import { z } from 'zod';

/** Dinheiro chega como string decimal ("4100.00", "-350.00"), nunca como número. */
export const esquemaValor = z.string().regex(/^-?\d+\.\d{2}$/);
