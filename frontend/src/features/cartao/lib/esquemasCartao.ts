import { z } from 'zod';
import type { Cartao } from '@/api/cartoes';
import type { Conta } from '@/api/contas';
import type {
  DadosEditarCartao,
  DadosNovoCartao,
  FaturaEmAberto,
} from '@/features/cartao/api/cartoes';
import { lerValorDigitado, negar, valorParaDigitar } from '@/lib/dinheiro';
import { VALOR_INVALIDO, valorPositivo } from '@/lib/esquemasDeCampo';
import type { Mes } from '@/lib/mes';
import {
  erroDoNumero,
  numeroEntre,
  regraDoFormulario,
  TIPOS_REGRA,
  type TipoRegra,
} from '@/lib/regraDeData';

const MAXIMO_NOME = 100;
const MAXIMO_DESCRICAO = 255;
export const MAIOR_FALTAM = 48;

const limiteOpcional = z
  .string()
  .trim()
  .refine((texto) => texto === '' || lerValorDigitado(texto) !== null, { error: VALOR_INVALIDO })
  .refine((texto) => lerValorDigitado(texto) !== '0.00', {
    error: 'O limite precisa ser maior que zero. Sem limite, deixe vazio.',
  });

/** Uma compra parcelada já em andamento: ao criar o cartão e depois. */
export const parcela = z.object({
  descricao: z
    .string()
    .trim()
    .max(MAXIMO_DESCRICAO, { error: `Use no máximo ${MAXIMO_DESCRICAO} caracteres.` }),
  valor: valorPositivo,
  faltam: z
    .string()
    .trim()
    .refine((texto) => numeroEntre(texto, MAIOR_FALTAM), {
      error: `Informe de 1 a ${MAIOR_FALTAM} parcelas.`,
    }),
});

/**
 * Serve para criar e editar. `faturas` são as que a tela mostra agora: só elas são conferidas, porque o valor
 * digitado para um mês que sumiu ao trocar as datas não aparece mais e não é enviado.
 */
export function esquemaCartaoForm(faturas: Pick<FaturaEmAberto, 'mesReferencia'>[]) {
  return z
    .object({
      nome: z
        .string()
        .trim()
        .min(1, { error: 'Informe o nome do cartão.' })
        .max(MAXIMO_NOME, { error: `Use no máximo ${MAXIMO_NOME} caracteres.` }),
      tipoFechamento: z.enum(TIPOS_REGRA),
      numeroFechamento: z.string().trim(),
      tipoVencimento: z.enum(TIPOS_REGRA),
      numeroVencimento: z.string().trim(),
      contaId: z.string().min(1, { error: 'Escolha a conta.' }),
      limite: limiteOpcional,
      /** Por mês da fatura. Vazio ou zero quer dizer que ainda não tem nada. */
      iniciais: z.record(z.string(), z.string()),
      parcelas: z.array(parcela),
    })
    .superRefine((form, ctx) => {
      const erro = (path: string[], message: string) =>
        ctx.addIssue({ code: 'custom', path, message });

      const noFechamento = erroDoNumero(form.tipoFechamento, form.numeroFechamento);
      const noVencimento = erroDoNumero(form.tipoVencimento, form.numeroVencimento);
      if (noFechamento) erro(['numeroFechamento'], noFechamento);
      if (noVencimento) erro(['numeroVencimento'], noVencimento);
      if (!noFechamento && !noVencimento && mesmoDia(form)) {
        erro(['numeroVencimento'], 'O cartão não pode fechar e vencer no mesmo dia.');
      }
      for (const { mesReferencia } of faturas) {
        if (valorInicial(form.iniciais[mesReferencia]) === null) {
          erro(['iniciais', mesReferencia], VALOR_INVALIDO);
        }
      }
    });
}

export type FormCartao = z.infer<ReturnType<typeof esquemaCartaoForm>>;

type CamposDasRegras = Pick<
  FormCartao,
  'tipoFechamento' | 'numeroFechamento' | 'tipoVencimento' | 'numeroVencimento'
>;

/** Pelos números das regras, como no backend (ADR 0027): o último dia conta como 31. */
function mesmoDia(form: CamposDasRegras): boolean {
  const dia = (tipo: TipoRegra, numero: string) => (tipo === 'ULTIMO_DIA' ? 31 : Number(numero));
  return (
    dia(form.tipoFechamento, form.numeroFechamento) ===
    dia(form.tipoVencimento, form.numeroVencimento)
  );
}

/** Null se o texto não é um valor; vazio vale zero. */
function valorInicial(texto: string | undefined) {
  return texto?.trim() ? lerValorDigitado(texto) : '0.00';
}

/**
 * O tipo do outro campo depois de trocar um deles. Os dois contam do mesmo jeito, por dia do mês ou por dia útil: ao
 * mudar o jeito em um, o outro muda junto. Null quando ele já serve.
 */
export function tipoDoOutro(escolhido: TipoRegra, outro: TipoRegra): TipoRegra | null {
  if ((escolhido === 'DIA_UTIL') === (outro === 'DIA_UTIL')) return null;
  return escolhido === 'DIA_UTIL' ? 'DIA_UTIL' : 'DIA_FIXO';
}

/** Null enquanto as regras estão incompletas ou não servem: aí não há busca das datas. */
export function parametrosDasDatas(form: CamposDasRegras): Record<string, string> | null {
  const fechamento = form.numeroFechamento.trim();
  const vencimento = form.numeroVencimento.trim();
  if (erroDoNumero(form.tipoFechamento, fechamento)) return null;
  if (erroDoNumero(form.tipoVencimento, vencimento)) return null;
  if (mesmoDia(form)) return null;

  return {
    fechamentoTipo: form.tipoFechamento,
    ...(form.tipoFechamento !== 'ULTIMO_DIA' && { fechamentoNumero: String(Number(fechamento)) }),
    vencimentoTipo: form.tipoVencimento,
    ...(form.tipoVencimento !== 'ULTIMO_DIA' && { vencimentoNumero: String(Number(vencimento)) }),
  };
}

const textoDoNumero = (numero: number | null) => (numero === null ? '' : String(numero));

/** `contas` são as que podem pagar a fatura: com mais de uma, nenhuma vem escolhida. */
export function valoresDoFormulario(contas: Conta[], cartao?: Cartao): FormCartao {
  return {
    nome: cartao?.nome ?? '',
    tipoFechamento: cartao?.fechamento.tipo ?? 'DIA_FIXO',
    numeroFechamento: cartao ? textoDoNumero(cartao.fechamento.numero) : '',
    tipoVencimento: cartao?.vencimento.tipo ?? 'DIA_FIXO',
    numeroVencimento: cartao ? textoDoNumero(cartao.vencimento.numero) : '',
    contaId: cartao?.conta.id ?? (contas.length === 1 ? contas[0].id : ''),
    limite: cartao?.limite ? valorParaDigitar(cartao.limite) : '',
    iniciais: {},
    parcelas: [],
  };
}

export function paraEditar(form: FormCartao): DadosEditarCartao {
  return {
    nome: form.nome,
    fechamento: regraDoFormulario(form.tipoFechamento, form.numeroFechamento),
    vencimento: regraDoFormulario(form.tipoVencimento, form.numeroVencimento),
    contaId: form.contaId,
    limite: form.limite ? lerValorDigitado(form.limite) : null,
  };
}

/** O formulário já validado, como a API recebe: a pessoa digita positivo, e as compras vão negativas. */
export function paraCriar(
  form: FormCartao,
  faturas: Pick<FaturaEmAberto, 'mesReferencia'>[],
): DadosNovoCartao {
  const valoresIniciais = faturas
    .map(({ mesReferencia }: { mesReferencia: Mes }) => ({
      mesReferencia,
      valor: valorInicial(form.iniciais[mesReferencia])!,
    }))
    .filter(({ valor }) => valor !== '0.00')
    .map(({ mesReferencia, valor }) => ({ mesReferencia, valor: negar(valor) }));

  return {
    ...paraEditar(form),
    valoresIniciais,
    parcelasEmAndamento: form.parcelas.map((p) => ({
      descricao: p.descricao || null,
      valorDaParcela: negar(lerValorDigitado(p.valor)!),
      faltam: Number(p.faltam),
    })),
  };
}
