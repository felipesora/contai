import { z } from 'zod';
import { esquemaCartao } from '@/api/cartoes';
import { api } from '@/api/client';
import { esquemaData, esquemaMes } from '@/api/esquemas';
import { ROTAS_CARTOES } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import type { ValorApi } from '@/lib/dinheiro';
import type { Mes } from '@/lib/mes';
import type { Regra } from '@/lib/regraDeData';

export type DadosEditarCartao = {
  nome: string;
  fechamento: Regra;
  vencimento: Regra;
  contaId: string;
  /** Null tira o limite. */
  limite: ValorApi | null;
};

/** Os valores são negativos, como os das compras. */
export type DadosNovoCartao = DadosEditarCartao & {
  valoresIniciais: { mesReferencia: Mes; valor: ValorApi }[];
  /** `faltam` não conta a parcela da fatura aberta, que já está no valor dela. */
  parcelasEmAndamento: { descricao: string | null; valorDaParcela: ValorApi; faltam: number }[];
};

const esquemaFaturaEmAberto = z.object({
  mesReferencia: esquemaMes,
  fechamento: esquemaData,
  vencimento: esquemaData,
  situacao: z.enum(['FECHADA', 'ABERTA']),
});

export type FaturaEmAberto = z.infer<typeof esquemaFaturaEmAberto>;

const enviar = (metodo: string, dados: unknown): RequestInit => ({
  method: metodo,
  body: JSON.stringify(dados),
});

export async function listarCartoesArquivados() {
  return validarResposta(z.array(esquemaCartao), await api<unknown>(ROTAS_CARTOES.arquivados));
}

/** As faturas em aberto de um cartão ainda não criado: as fechadas que não venceram e, por último, a aberta. */
export async function buscarFaturasEmAberto(parametros: Record<string, string>) {
  return validarResposta(
    z.array(esquemaFaturaEmAberto),
    await api<unknown>(ROTAS_CARTOES.datas(parametros)),
  );
}

export async function criarCartao(dados: DadosNovoCartao) {
  return validarResposta(
    esquemaCartao,
    await api<unknown>(ROTAS_CARTOES.cartoes, enviar('POST', dados)),
  );
}

/** Mudar as datas pode passar compras ainda não pagas para outra fatura. */
export async function editarCartao(cartaoId: string, dados: DadosEditarCartao) {
  return validarResposta(
    esquemaCartao,
    await api<unknown>(ROTAS_CARTOES.cartao(cartaoId), enviar('PUT', dados)),
  );
}

/** Com fatura por pagar, contando as parcelas futuras: 422. */
export async function arquivarCartao(cartaoId: string) {
  await api<void>(ROTAS_CARTOES.arquivar(cartaoId), { method: 'POST' });
}

export async function desarquivarCartao(cartaoId: string) {
  await api<void>(ROTAS_CARTOES.desarquivar(cartaoId), { method: 'POST' });
}

/** Com compras ou usado por uma recorrência: 422, e o caminho é arquivar. */
export async function excluirCartao(cartaoId: string) {
  await api<void>(ROTAS_CARTOES.cartao(cartaoId), { method: 'DELETE' });
}
