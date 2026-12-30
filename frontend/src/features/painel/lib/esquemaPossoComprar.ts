import { z } from 'zod';
import type { PedidoDeCompra } from '@/features/painel/api/possoComprar';
import { lerValorDigitado, paraCentavos } from '@/lib/dinheiro';

export const MAXIMO_DE_PARCELAS = 12;

const lerPositivo = (texto: string) => {
  const valor = lerValorDigitado(texto);
  return valor === '0.00' ? null : valor;
};

export const esquemaDaCompra = z
  .object({
    valor: z.string().refine((texto) => lerPositivo(texto) !== null, {
      error: 'Digite o valor da compra, por exemplo 2.000,00.',
    }),
    valorAVista: z
      .string()
      .trim()
      .refine((texto) => texto === '' || lerPositivo(texto) !== null, {
        error: 'Confira o preço à vista, ou deixe em branco.',
      }),
    parcelasMaximas: z.string(),
    cartaoId: z.string(),
  })
  .superRefine((form, ctx) => {
    const valor = lerPositivo(form.valor);
    const aVista = lerPositivo(form.valorAVista);
    if (valor && aVista && paraCentavos(aVista) > paraCentavos(valor)) {
      ctx.addIssue({
        code: 'custom',
        path: ['valorAVista'],
        message: 'O preço à vista não pode ser maior que o valor da compra.',
      });
    }
  });

export type FormDaCompra = z.infer<typeof esquemaDaCompra>;

export const COMPRA_VAZIA: FormDaCompra = {
  valor: '',
  valorAVista: '',
  parcelasMaximas: String(MAXIMO_DE_PARCELAS),
  cartaoId: '',
};

/** O que está digitado, como a API recebe. Null enquanto não é válido. */
export function lerPedido(
  digitado: FormDaCompra,
  cartoes: readonly { id: string }[],
): PedidoDeCompra | null {
  const { success, data: form } = esquemaDaCompra.safeParse(digitado);
  if (!success) return null;
  // Com um cartão só não há campo, e o escolhido pode ter sido arquivado em outra aba
  const cartao = cartoes.find(({ id }) => id === form.cartaoId) ?? cartoes.at(0);
  return {
    valor: lerValorDigitado(form.valor)!,
    valorAVista: lerValorDigitado(form.valorAVista),
    parcelasMaximas: Number(form.parcelasMaximas),
    cartaoId: cartao?.id ?? null,
  };
}

export function mesmoPedido(a: PedidoDeCompra | null, b: PedidoDeCompra | null): boolean {
  if (!a || !b) return a === b;
  return (
    a.valor === b.valor &&
    a.valorAVista === b.valorAVista &&
    a.parcelasMaximas === b.parcelasMaximas &&
    a.cartaoId === b.cartaoId
  );
}
