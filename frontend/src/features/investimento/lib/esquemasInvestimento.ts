import { z } from 'zod';
import type { DadosNovoInvestimento } from '@/features/investimento/api/investimentos';
import { lerValorDigitado } from '@/lib/dinheiro';
import { dataAteHoje, VALOR_INVALIDO, valorPositivo } from '@/lib/esquemasDeCampo';

const MAXIMO_TEXTO = 100;

const texto = z
  .string()
  .trim()
  .max(MAXIMO_TEXTO, { error: `Use no máximo ${MAXIMO_TEXTO} caracteres.` });

const esquemaJaAplicado = z.object({
  aplicado: valorPositivo,
  // Pode ser zero: o produto que perdeu tudo
  valorHoje: z
    .string()
    .trim()
    .refine((digitado) => digitado === '' || lerValorDigitado(digitado) !== null, {
      error: VALOR_INVALIDO,
    }),
});

const esquemaAplicacao = z.object({
  contaId: z.string().min(1, { error: 'Escolha a conta.' }),
  valor: valorPositivo,
  data: dataAteHoje,
});

const camposDoProduto = {
  nome: texto.min(1, { error: 'Informe o nome do produto.' }),
  tipo: texto.min(1, { error: 'Informe o tipo do produto.' }),
  instituicao: texto,
};

/** Quanto vale ou quanto já estava aplicado: zero é aceito. */
const valorOuZero = z
  .string()
  .trim()
  .min(1, { error: 'Informe o valor.' })
  .refine((digitado) => lerValorDigitado(digitado) !== null, { error: VALOR_INVALIDO });

export const esquemaValorInformado = z.object({ valor: valorOuZero, data: dataAteHoje });

export const esquemaEditarInvestimento = z.object({
  ...camposDoProduto,
  aplicadoInicial: valorOuZero,
});

/**
 * Os blocos têm o nome dos da API, para o erro de campo que vier dela cair no campo certo. Só o bloco da resposta
 * escolhida é validado: o outro está escondido, e um erro nele prenderia a pessoa sem ela ver por quê.
 */
export const esquemaNovoInvestimento = z
  .object({
    ...camposDoProduto,
    jaEstaAplicado: z.enum(['sim', 'nao']),
    jaAplicado: z.object({ aplicado: z.string(), valorHoje: z.string() }),
    aplicacao: z.object({
      contaId: z.string(),
      valor: z.string(),
      data: z.string(),
      jaSaiuDaConta: z.enum(['sim', 'nao']),
    }),
  })
  .superRefine((form, contexto) => {
    const [bloco, resultado] =
      form.jaEstaAplicado === 'sim'
        ? (['jaAplicado', esquemaJaAplicado.safeParse(form.jaAplicado)] as const)
        : (['aplicacao', esquemaAplicacao.safeParse(form.aplicacao)] as const);
    for (const { path, message } of resultado.error?.issues ?? []) {
      contexto.addIssue({ code: 'custom', message, path: [bloco, ...path] });
    }
  });

export type FormNovoInvestimento = z.infer<typeof esquemaNovoInvestimento>;

/** `noDiaDoSaldo`: a pergunta "já tinha saído do saldo?" estava na tela. Fora desse dia, a resposta não vale. */
export function paraCriar(
  form: FormNovoInvestimento,
  noDiaDoSaldo: boolean,
): DadosNovoInvestimento {
  const produto = {
    nome: form.nome.trim(),
    tipo: form.tipo.trim(),
    instituicao: form.instituicao.trim() || null,
  };
  // O esquema já validou os textos: aqui eles sempre viram um valor
  if (form.jaEstaAplicado === 'sim') {
    const { aplicado, valorHoje } = form.jaAplicado;
    return {
      ...produto,
      jaAplicado: {
        aplicado: lerValorDigitado(aplicado)!,
        valorHoje: valorHoje.trim() ? lerValorDigitado(valorHoje) : null,
      },
    };
  }
  const { contaId, valor, data, jaSaiuDaConta } = form.aplicacao;
  return {
    ...produto,
    aplicacao: {
      contaId,
      valor: lerValorDigitado(valor)!,
      data,
      incluidoNoSaldoDaConta: noDiaDoSaldo ? jaSaiuDaConta === 'sim' : undefined,
    },
  };
}
