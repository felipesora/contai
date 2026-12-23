import { z } from 'zod';
import type { FaturaDaCompra } from '@/api/cartoes';
import type { DadosParcelada } from '@/features/cartao/api/faturas';
import {
  deCentavos,
  dividirEmParcelas,
  lerValorDigitado,
  negar,
  paraCentavos,
} from '@/lib/dinheiro';
import { valorPositivo } from '@/lib/esquemasDeCampo';
import { somarMeses, type Mes } from '@/lib/mes';
import { numeroEntre } from '@/lib/regraDeData';

const MAXIMO_DESCRICAO = 255;
const MAIOR_VEZES = 48;

const campos = {
  descricao: z
    .string()
    .trim()
    .max(MAXIMO_DESCRICAO, { error: `Use no máximo ${MAXIMO_DESCRICAO} caracteres.` }),
  valorTotal: valorPositivo,
  /** Em quantas vezes a compra original foi parcelada. */
  parcelas: z.string().trim(),
  /** Só as de antes da fatura atual. */
  pagas: z.string().trim(),
  /** Se a parcela da fatura atual já foi contada no app. Só vale quando a tela pergunta. */
  incluida: z.enum(['SIM', 'NAO']),
};

const camposDaParcelada = z.object(campos);
export type CamposDaParcelada = z.infer<typeof camposDaParcelada>;

function lerVezes(texto: string): number | null {
  const vezes = texto.trim();
  return numeroEntre(vezes, MAIOR_VEZES) && Number(vezes) > 1 ? Number(vezes) : null;
}

function lerPagas(texto: string, vezes: number): number | null {
  const pagas = texto.trim();
  return /^\d{1,2}$/.test(pagas) && Number(pagas) < vezes ? Number(pagas) : null;
}

/** Os mesmos limites do backend, com o erro no campo. */
function conferir(form: CamposDaParcelada, ctx: z.RefinementCtx) {
  const erro = (campo: keyof CamposDaParcelada, message: string) =>
    ctx.addIssue({ code: 'custom', path: [campo], message });

  const vezes = lerVezes(form.parcelas);
  if (vezes === null) {
    erro('parcelas', `Informe de 2 a ${MAIOR_VEZES} vezes.`);
    return;
  }
  if (lerPagas(form.pagas, vezes) === null) {
    erro('pagas', `Informe de 0 a ${vezes - 1}.`);
  }
  const valor = lerValorDigitado(form.valorTotal);
  if (valor && valor !== '0.00' && paraCentavos(valor) < BigInt(vezes)) {
    erro('valorTotal', 'Cada parcela deve ter pelo menos R$ 0,01.');
  }
}

/** Uma compra parcelada no cadastro do cartão. */
export const esquemaParceladaDoCadastro = camposDaParcelada.superRefine(conferir);

/** A da tela avulsa tem também a categoria: "" é "Sem categoria", e vira null antes de enviar. */
export const esquemaParcelada = z
  .object({ ...campos, categoriaId: z.string() })
  .superRefine(conferir);

export type FormParcelada = z.infer<typeof esquemaParcelada>;

export const PARCELADA_VAZIA: CamposDaParcelada = {
  descricao: '',
  valorTotal: '',
  parcelas: '',
  pagas: '0',
  incluida: 'SIM',
};

/** A fatura que recebe as compras de hoje, e como saber se a parcela dela já está no app. */
export type FaturaAtual = {
  mes: Mes;
  /** Onde a parcela dela pode já estar. Null quando não há o que perguntar, e aí vale `incluidaSemPerguntar`. */
  pergunta: 'NO_APP' | 'NO_VALOR_INFORMADO' | null;
  incluidaSemPerguntar: boolean;
};

export function estaIncluida(
  { pergunta, incluidaSemPerguntar }: FaturaAtual,
  { incluida }: Pick<CamposDaParcelada, 'incluida'>,
): boolean {
  return pergunta === null ? incluidaSemPerguntar : incluida === 'SIM';
}

/**
 * Na tela avulsa. A atual vem da API, e não das datas no navegador, porque o fechamento pode ter sido ajustado. Se ela
 * não recebe mais compras, só a próxima serve, e não há o que perguntar.
 */
export function faturaAtualDoCartao({ sugerida, opcoes }: FaturaDaCompra): FaturaAtual {
  const recebe = recebeCompras(opcoes, sugerida.mesReferencia);
  return {
    mes: sugerida.mesReferencia,
    pergunta: recebe ? 'NO_APP' : null,
    incluidaSemPerguntar: true,
  };
}

export const recebeCompras = (opcoes: FaturaDaCompra['opcoes'], mes: Mes) =>
  opcoes.some((o) => o.mesReferencia === mes);

export const primeiraFatura = (atual: Mes, incluida: boolean): Mes =>
  incluida ? somarMeses(atual, 1) : atual;

/** O número da parcela que cai na fatura atual. Null enquanto as parcelas digitadas não fecham. */
export function parcelaDaAtual(form: Pick<CamposDaParcelada, 'parcelas' | 'pagas'>) {
  const vezes = lerVezes(form.parcelas);
  const pagas = vezes === null ? null : lerPagas(form.pagas, vezes);
  return pagas === null ? null : pagas + 1;
}

/**
 * A prévia do que o app vai criar, com valores positivos. Quem decide é o backend (`ParceladaInformada`), com a mesma
 * regra: a sobra dos centavos é da 1ª parcela da compra original. Null enquanto falta algum campo.
 */
export function oQueFalta(
  form: Pick<CamposDaParcelada, 'valorTotal' | 'parcelas' | 'pagas'>,
  incluida: boolean,
) {
  const valor = lerValorDigitado(form.valorTotal);
  const vezes = lerVezes(form.parcelas);
  const pagas = vezes === null ? null : lerPagas(form.pagas, vezes);
  if (!valor || vezes === null || pagas === null || paraCentavos(valor) < BigInt(vezes)) {
    return null;
  }
  const anteriores = incluida ? pagas + 1 : pagas;
  const faltam = vezes - anteriores;
  const { primeira, demais } = dividirEmParcelas(valor, vezes);
  return {
    faltam,
    /** A primeira que vai ser criada, que pode ter a sobra dos centavos. */
    primeira: anteriores === 0 ? primeira : demais,
    demais,
    total: anteriores === 0 ? valor : deCentavos(paraCentavos(demais) * BigInt(faltam)),
  };
}

export type OQueFalta = NonNullable<ReturnType<typeof oQueFalta>>;

/** O formulário já validado, como a API recebe: a pessoa digita positivo, e a compra vai negativa. */
export function paraParcelada(form: CamposDaParcelada, atual: FaturaAtual): DadosParcelada {
  return {
    descricao: form.descricao || null,
    valorTotal: negar(lerValorDigitado(form.valorTotal)!),
    parcelas: Number(form.parcelas),
    pagas: Number(form.pagas),
    faturaAtualIncluida: estaIncluida(atual, form),
    faturaAtual: atual.mes,
  };
}
