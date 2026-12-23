import { z } from 'zod';
import { esquemaFaturaResumida, SITUACOES_FATURA } from '@/api/cartoes';
import { api } from '@/api/client';
import { esquemaData, esquemaMes, esquemaValor } from '@/api/esquemas';
import { ROTAS_CARTOES } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import type { ValorApi } from '@/lib/dinheiro';
import type { Mes } from '@/lib/mes';

export const TIPOS_COMPRA = ['COMPRA', 'ESTORNO'] as const;

const esquemaCategoria = z.object({ id: z.string(), nome: z.string() });

const esquemaItem = z.object({
  compraId: z.string(),
  tipo: z.enum(TIPOS_COMPRA),
  data: esquemaData,
  descricao: z.string().nullable(),
  parcela: z.number().int(),
  parcelas: z.number().int(),
  /** As da compra original que vieram antes das do app: só para mostrar (ADR 0027). */
  parcelasAnteriores: z.number().int(),
  /** O da parcela desta fatura: compra negativa, estorno positivo. */
  valor: esquemaValor,
  /** O total, com todas as parcelas. */
  valorDaCompra: esquemaValor,
  /** Pode estar arquivada. Null é "Sem categoria". */
  categoria: esquemaCategoria.nullable(),
  primeiraFatura: esquemaMes,
  /** A pessoa escolheu a fatura, em vez de deixar o app ir pela data. */
  faturaEscolhida: z.boolean(),
});

export const esquemaFatura = z.object({
  cartaoId: z.string(),
  mesReferencia: esquemaMes,
  situacao: z.enum(SITUACOES_FATURA),
  fechamento: esquemaData,
  fechamentoAjustado: z.boolean(),
  vencimento: esquemaData,
  vencimentoAjustado: z.boolean(),
  /** O que sobrou da fatura anterior, já somado no total. "0.00" se não sobrou nada. */
  creditoAnterior: esquemaValor,
  total: esquemaValor,
  /** O mês da fatura paga que quitou esta junto: com ele, ela não muda mais (ADR 0027). Null nas outras. */
  quitadaNaFatura: esquemaMes.nullable(),
  pagamento: z
    .object({
      lancamentoId: z.string(),
      data: esquemaData,
      conta: z.object({ id: z.string(), nome: z.string(), arquivada: z.boolean() }),
    })
    .nullable(),
  /** Do mais novo para o mais antigo. */
  itens: z.array(esquemaItem),
});

const esquemaParcelada = z.object({
  compraId: z.string(),
  descricao: z.string().nullable(),
  data: esquemaData,
  /** Pode estar arquivada. Null é "Sem categoria". */
  categoria: esquemaCategoria.nullable(),
  /** O total, com as parcelas já pagas. Os valores são negativos, como nas compras. */
  valorDaCompra: esquemaValor,
  parcelas: z.number().int(),
  /** As da compra original que vieram antes das do app: só para mostrar (ADR 0027). */
  parcelasAnteriores: z.number().int(),
  parcelasRestantes: z.number().int().positive(),
  valorRestante: esquemaValor,
  /** O mês da primeira parcela que falta pagar. */
  proximaFatura: esquemaMes,
  valorDaProximaParcela: esquemaValor,
  ultimaFatura: esquemaMes,
});

/** A que termina antes vem primeiro. */
const esquemaParceladas = z.object({
  totalRestante: esquemaValor,
  compras: z.array(esquemaParcelada),
});

const esquemaCompra = z.object({
  id: z.string(),
  primeiraFatura: esquemaMes,
  ultimaFatura: esquemaMes,
});

const esquemaCompraEmAndamento = esquemaCompra.extend({
  parcelas: z.number().int(),
  parcelasAnteriores: z.number().int(),
});

export type Fatura = z.infer<typeof esquemaFatura>;
export type ItemDaFatura = z.infer<typeof esquemaItem>;
export type TipoCompra = ItemDaFatura['tipo'];
export type Parcelada = z.infer<typeof esquemaParcelada>;
export type Parceladas = z.infer<typeof esquemaParceladas>;
export type Compra = z.infer<typeof esquemaCompra>;
export type CompraEmAndamento = z.infer<typeof esquemaCompraEmAndamento>;

export type DadosEditarCompra = {
  /** O total, com sinal: compra negativa, estorno positivo. */
  valor: ValorApi;
  parcelas: number;
  data: string;
  descricao: string | null;
  categoriaId: string | null;
  /** Só quando a pessoa escolheu a fatura: sem ele, o app vai pela data e recalcula se as datas do cartão mudarem. */
  mesFatura?: Mes;
};

/** O tipo só na criação: depois ele não muda. */
export type DadosNovaCompra = DadosEditarCompra & { tipo: TipoCompra };

/** O que a pessoa sabe da compra que já está pagando. O que falta, quem calcula é a API. */
export type DadosParcelada = {
  descricao: string | null;
  /** O da compra original inteira, negativo. */
  valorTotal: ValorApi;
  /** As da compra original. */
  parcelas: number;
  /** Só as de antes da fatura atual. */
  pagas: number;
  faturaAtualIncluida: boolean;
  /** A que a tela mostrou. Se já é outra, a API recusa: as respostas valiam para esta. */
  faturaAtual: Mes;
};

export type DadosCompraEmAndamento = DadosParcelada & { categoriaId: string | null };

export type DadosAjustarDatas = {
  /** Null volta para a data da regra. */
  fechamento: string | null;
  vencimento: string | null;
};

const enviar = (metodo: string, dados: unknown): RequestInit => ({
  method: metodo,
  body: JSON.stringify(dados),
});

/** Da primeira até a última com parcelas, e pelo menos até a aberta. */
export async function listarFaturas(cartaoId: string) {
  return validarResposta(
    z.array(esquemaFaturaResumida),
    await api<unknown>(ROTAS_CARTOES.faturas(cartaoId)),
  );
}

/** Antes da primeira fatura do cartão: 404. */
export async function buscarFatura(cartaoId: string, mes: Mes) {
  return validarResposta(esquemaFatura, await api<unknown>(ROTAS_CARTOES.fatura(cartaoId, mes)));
}

/** As compras parceladas que ainda faltam pagar, também de cartão arquivado. */
export async function listarParceladas(cartaoId: string) {
  return validarResposta(esquemaParceladas, await api<unknown>(ROTAS_CARTOES.parceladas(cartaoId)));
}

/** Pode passar compras para a fatura vizinha. Fatura paga ou datas fora de ordem: 422. */
export async function ajustarDatas(cartaoId: string, mes: Mes, dados: DadosAjustarDatas) {
  await api<unknown>(ROTAS_CARTOES.datasDaFatura(cartaoId, mes), enviar('PUT', dados));
}

export async function criarCompra(cartaoId: string, dados: DadosNovaCompra) {
  return validarResposta(
    esquemaCompra,
    await api<unknown>(ROTAS_CARTOES.compras(cartaoId), enviar('POST', dados)),
  );
}

export async function criarCompraEmAndamento(cartaoId: string, dados: DadosCompraEmAndamento) {
  return validarResposta(
    esquemaCompraEmAndamento,
    await api<unknown>(ROTAS_CARTOES.comprasEmAndamento(cartaoId), enviar('POST', dados)),
  );
}

export async function editarCompra(compraId: string, dados: DadosEditarCompra) {
  return validarResposta(
    esquemaCompra,
    await api<unknown>(ROTAS_CARTOES.compra(compraId), enviar('PUT', dados)),
  );
}

/** Vale mesmo com a fatura paga. */
export async function trocarCategoriaDaCompra(compraId: string, categoriaId: string | null) {
  await api<unknown>(ROTAS_CARTOES.categoriaDaCompra(compraId), enviar('PATCH', { categoriaId }));
}

/** Com todas as parcelas. */
export async function excluirCompra(compraId: string) {
  await api<void>(ROTAS_CARTOES.compra(compraId), { method: 'DELETE' });
}
