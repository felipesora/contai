import { z } from 'zod';
import { esquemaValor } from '@/api/esquemas';
import {
  TIPOS_COMPRA,
  type DadosNovaCompra,
  type ItemDaFatura,
  type TipoCompra,
} from '@/features/cartao/api/faturas';
import { hojeIso } from '@/lib/datas';
import { lerValorDigitado, negar, paraCentavos, valorParaDigitar } from '@/lib/dinheiro';
import { dataAteHoje, valorPositivo } from '@/lib/esquemasDeCampo';
import type { Mes } from '@/lib/mes';
import { numeroEntre } from '@/lib/regraDeData';

const MAXIMO_DESCRICAO = 255;
// Mesmo limite da Compra do backend
const MAIOR_PARCELAS = 48;

/** `exigeFatura`: pela data, a compra não é aceita, e a pessoa precisa escolher outra fatura. */
export function esquemaCompraForm({ exigeFatura }: { exigeFatura: boolean }) {
  return z
    .object({
      tipo: z.enum(TIPOS_COMPRA),
      valor: valorPositivo,
      parcelas: z.string().trim(),
      data: dataAteHoje,
      descricao: z
        .string()
        .trim()
        .max(MAXIMO_DESCRICAO, { error: `Use no máximo ${MAXIMO_DESCRICAO} caracteres.` }),
      // "" é a opção "Sem categoria" do select; vira null antes de enviar
      categoriaId: z.string(),
      /** "" vai pela data */
      mesFatura: z.string(),
    })
    .superRefine((form, ctx) => {
      if (form.tipo === 'COMPRA') {
        const valor = lerValorDigitado(form.valor);
        if (!numeroEntre(form.parcelas, MAIOR_PARCELAS)) {
          ctx.addIssue({
            code: 'custom',
            path: ['parcelas'],
            message: `Informe de 1 a ${MAIOR_PARCELAS} parcelas.`,
          });
        } else if (valor && paraCentavos(valor) < BigInt(form.parcelas)) {
          ctx.addIssue({
            code: 'custom',
            path: ['parcelas'],
            message: 'Cada parcela deve ter pelo menos R$ 0,01.',
          });
        }
      }
      if (exigeFatura && !form.mesFatura) {
        ctx.addIssue({ code: 'custom', path: ['mesFatura'], message: 'Escolha a fatura.' });
      }
    });
}

export type FormCompra = z.infer<ReturnType<typeof esquemaCompraForm>>;

/** O valor da compra para a conta das parcelas, ou null se ainda não dá para dividir. */
export function parcelasDigitadas(form: Pick<FormCompra, 'tipo' | 'valor' | 'parcelas'>) {
  const valor = lerValorDigitado(form.valor);
  const parcelas = form.parcelas.trim();
  if (form.tipo !== 'COMPRA' || !valor || !numeroEntre(parcelas, MAIOR_PARCELAS)) return null;
  const numero = Number(parcelas);
  if (numero === 1 || paraCentavos(valor) < BigInt(numero)) return null;
  return { valor, parcelas: numero };
}

const esquemaEstorno = z.object({
  descricao: z.string().nullable(),
  categoriaId: z.string().nullable(),
  /** O total, negativo como na API, e as parcelas. É só uma dica: inválido, não derruba o resto do estorno. */
  compra: z
    .object({
      valor: esquemaValor,
      parcelas: z.number().int().positive(),
      parcelasAnteriores: z.number().int(),
    })
    .optional()
    .catch(undefined),
});

/** O estorno de uma compra já vem com a descrição e a categoria dela. */
export type Estorno = z.infer<typeof esquemaEstorno>;

export function valoresDaCompra(item?: ItemDaFatura, estorno?: Estorno): FormCompra {
  return {
    tipo: item?.tipo ?? (estorno ? 'ESTORNO' : 'COMPRA'),
    // O total, e não o da parcela; a pessoa vê positivo, e o sinal vem do tipo
    valor: item ? valorParaDigitar(item.valorDaCompra) : '',
    parcelas: String(item?.parcelas ?? 1),
    data: item?.data ?? hojeIso(),
    descricao: (item ?? estorno)?.descricao ?? '',
    categoriaId: item?.categoria?.id ?? estorno?.categoriaId ?? '',
    mesFatura: item?.faturaEscolhida ? item.primeiraFatura : '',
  };
}

/** O formulário já validado, como a API recebe. */
export function paraApi(form: FormCompra): DadosNovaCompra {
  const valor = lerValorDigitado(form.valor)!;
  const ehCompra: boolean = form.tipo === ('COMPRA' satisfies TipoCompra);
  return {
    tipo: form.tipo,
    valor: ehCompra ? negar(valor) : valor,
    // O estorno nunca é parcelado
    parcelas: ehCompra ? Number(form.parcelas) : 1,
    data: form.data,
    descricao: form.descricao || null,
    categoriaId: form.categoriaId || null,
    ...(form.mesFatura && { mesFatura: form.mesFatura as Mes }),
  };
}

/** O que a tela da fatura passa pelo `state` do Link em "Registrar estorno". */
export type EstadoDoEstorno = { estorno: Estorno };

const esquemaEstado = z.object({ estorno: esquemaEstorno });

/** `estado` é o `location.state`, que pode ser qualquer coisa. */
export function estornoDoEstado(estado: unknown): Estorno | undefined {
  const lido = esquemaEstado.safeParse(estado);
  return lido.success ? lido.data.estorno : undefined;
}
