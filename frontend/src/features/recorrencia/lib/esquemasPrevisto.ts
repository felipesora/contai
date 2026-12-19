import { z } from 'zod';
import { dataAteHoje, valorPositivo } from '@/lib/esquemasDeCampo';
import { formatarData } from '@/lib/formatadores';

/**
 * Os mesmos campos do lançamento: confirmar cria uma receita ou despesa comum (ADR 0026). Recebe a data
 * de referência da conta escolhida, que muda quando a pessoa troca a conta.
 */
export function esquemaConfirmar(dataReferencia?: string) {
  return z
    .object({
      valor: valorPositivo,
      data: dataAteHoje,
      contaId: z.string().min(1, { error: 'Escolha a conta.' }),
      // Data anterior à referência: o valor já estava no saldo informado? Começa sem resposta
      jaEstavaAntes: z.enum(['', 'sim', 'nao']),
      // Rádio "sim"/"não": só vale no dia da data de referência da conta
      jaEstavaNoSaldo: z.enum(['sim', 'nao']),
    })
    .superRefine((form, ctx) => {
      if (!dataReferencia || form.data >= dataReferencia) return;
      if (form.jaEstavaAntes === '') {
        ctx.addIssue({
          code: 'custom',
          path: ['jaEstavaAntes'],
          message: 'Responda se esse valor já estava no saldo.',
        });
      }
      // "Não" quer dizer que o dinheiro entrou ou saiu depois do saldo informado: a data precisa mostrar isso
      if (form.jaEstavaAntes === 'nao') {
        ctx.addIssue({
          code: 'custom',
          path: ['data'],
          message: `Se não estava no saldo, a data precisa ser de ${formatarData(dataReferencia)} em diante.`,
        });
      }
    });
}

export type FormConfirmar = z.infer<ReturnType<typeof esquemaConfirmar>>;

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
