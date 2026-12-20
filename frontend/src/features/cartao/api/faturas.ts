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
  total: esquemaValor,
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

const esquemaResumo = z.object({
  mesReferencia: esquemaMes,
  fechamento: esquemaData,
  vencimento: esquemaData,
  situacao: z.enum(SITUACOES_FATURA),
});

/** Se `sugerida` não está em `opcoes`, a compra nessa data só é aceita em outra fatura. */
const esquemaFaturaDaCompra = z.object({ sugerida: esquemaResumo, opcoes: z.array(esquemaResumo) });

const esquemaCompra = z.object({
  id: z.string(),
  primeiraFatura: esquemaMes,
  ultimaFatura: esquemaMes,
});

export type Fatura = z.infer<typeof esquemaFatura>;
export type ItemDaFatura = z.infer<typeof esquemaItem>;
export type TipoCompra = ItemDaFatura['tipo'];
export type ResumoDaFatura = z.infer<typeof esquemaResumo>;
export type FaturaDaCompra = z.infer<typeof esquemaFaturaDaCompra>;
export type Compra = z.infer<typeof esquemaCompra>;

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

export type DadosAjustarDatas = {
  /** Null volta para a data da regra. */
  fechamento: string | null;
  vencimento: string | null;
};

export type DadosPagar = {
  data: string;
  contaId: string;
  /** O que a pessoa viu, com sinal: se mudou desde então, a API recusa. */
  total: ValorApi;
  incluidoNoSaldoInicial: boolean;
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

export async function buscarFaturaDaCompra(cartaoId: string, data: string) {
  return validarResposta(
    esquemaFaturaDaCompra,
    await api<unknown>(ROTAS_CARTOES.faturaDaCompra(cartaoId, data)),
  );
}

/** Pode passar compras para a fatura vizinha. Fatura paga ou datas fora de ordem: 422. */
export async function ajustarDatas(cartaoId: string, mes: Mes, dados: DadosAjustarDatas) {
  await api<unknown>(ROTAS_CARTOES.datasDaFatura(cartaoId, mes), enviar('PUT', dados));
}

/** Cria o lançamento que tira o dinheiro da conta. Só fatura fechada ou atrasada. */
export async function pagarFatura(cartaoId: string, mes: Mes, dados: DadosPagar) {
  await api<unknown>(ROTAS_CARTOES.pagar(cartaoId, mes), enviar('POST', dados));
}

export async function criarCompra(cartaoId: string, dados: DadosNovaCompra) {
  return validarResposta(
    esquemaCompra,
    await api<unknown>(ROTAS_CARTOES.compras(cartaoId), enviar('POST', dados)),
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
