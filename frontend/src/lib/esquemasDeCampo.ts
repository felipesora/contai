import { z } from 'zod';
import { hojeIso } from '@/lib/datas';
import { lerValorDigitado } from '@/lib/dinheiro';

export const VALOR_INVALIDO = 'Informe um valor como 4.100,00.';

/** Valor digitado em reais; a conversão para o formato da API fica com {@link lerValorDigitado}. */
export const valorPositivo = z
  .string()
  .trim()
  .min(1, { error: 'Informe o valor.' })
  .refine((texto) => lerValorDigitado(texto) !== null, { error: VALOR_INVALIDO })
  .refine((texto) => lerValorDigitado(texto) !== '0.00', {
    error: 'O valor precisa ser maior que zero.',
  });

export const DATA_FUTURA = 'A data não pode ser depois de hoje.';

/**
 * Todo lançamento já aconteceu (ADR 0022): o previsto vem das recorrências. O backend recusa do mesmo jeito;
 * aqui o erro aparece antes de enviar. "Hoje" é lido na hora de validar, para valer depois da meia-noite.
 */
export const dataAteHoje = z
  .string()
  .regex(/^\d{4}-\d{2}-\d{2}$/, { error: 'Informe a data.' })
  .refine((iso) => iso <= hojeIso(), { error: DATA_FUTURA });
