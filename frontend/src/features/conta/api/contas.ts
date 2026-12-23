import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaConta, type TipoConta } from '@/api/contas';
import { esquemaData, esquemaValor } from '@/api/esquemas';
import { ROTAS_CONTAS, ROTAS_LANCAMENTOS } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import type { ValorApi } from '@/lib/dinheiro';
import type { Mes } from '@/lib/mes';

/**
 * Só em transferência que envolve um produto, arquivado ou não. Nula também entre dois produtos, que só existe em dado
 * antigo (ADR 0030): aí vem só o `produtoId`, o de destino.
 */
const esquemaNatureza = z.enum(['INVESTIMENTO', 'RESGATE']).nullable();

export const esquemaLancamento = z.object({
  id: z.string(),
  contaId: z.string(),
  tipo: z.enum(['RECEITA', 'DESPESA', 'TRANSFERENCIA', 'SALDO_INICIAL', 'PAGAMENTO_FATURA']),
  valor: esquemaValor,
  data: esquemaData,
  descricao: z.string().nullable(),
  transferenciaId: z.string().nullable(),
  incluidoNoSaldoInicial: z.boolean(),
  // Só em transferência: a conta da outra linha, mesmo que esteja arquivada.
  outraConta: z.object({ id: z.string(), nome: z.string() }).nullable(),
  // Só em receita e despesa, e mesmo que esteja arquivada. Null é "Sem categoria".
  categoria: z.object({ id: z.string(), nome: z.string() }).nullable(),
  natureza: esquemaNatureza,
  produtoId: z.string().nullable(),
});

const esquemaContaDoItem = z.object({ id: z.string(), nome: z.string(), arquivada: z.boolean() });

/**
 * Item de GET /api/lancamentos/do-mes. Receita e despesa têm o valor com sinal. A transferência é um item
 * só: `id` é o da linha de saída, `conta` é a origem, `contaDestino` o destino e `valor` é positivo.
 */
export const esquemaLancamentoDoMes = z.object({
  id: z.string(),
  transferenciaId: z.string().nullable(),
  tipo: z.enum(['RECEITA', 'DESPESA', 'TRANSFERENCIA', 'PAGAMENTO_FATURA']),
  natureza: esquemaNatureza,
  // Vem também na receita e na despesa antigas de um produto
  produtoId: z.string().nullable(),
  // Acompanha a natureza: a resposta gravada na linha da conta comum
  incluidoNoSaldoDaConta: z.boolean().nullable(),
  valor: esquemaValor,
  data: esquemaData,
  descricao: z.string().nullable(),
  conta: esquemaContaDoItem,
  contaDestino: esquemaContaDoItem.nullable(),
  categoria: z.object({ id: z.string(), nome: z.string() }).nullable(),
});

const esquemaTransferencia = z.object({
  transferenciaId: z.string(),
  saida: esquemaLancamento,
  entrada: esquemaLancamento,
});

export type Lancamento = z.infer<typeof esquemaLancamento>;
export type TipoLancamento = Lancamento['tipo'];
export type LancamentoDoMes = z.infer<typeof esquemaLancamentoDoMes>;

export type DadosNovaConta = {
  nome: string;
  tipo: TipoConta;
  instituicao: string | null;
  saldoDeHoje: ValorApi;
};

export type DadosNovoLancamento = {
  contaId: string;
  tipo: 'RECEITA' | 'DESPESA';
  valor: ValorApi;
  data: string;
  descricao: string | null;
  /** Null é "Sem categoria". Na edição, ausente ou null tira a categoria: envie sempre a atual. */
  categoriaId: string | null;
  incluidoNoSaldoInicial: boolean;
};

export type DadosNovaTransferencia = {
  contaOrigemId: string;
  contaDestinoId: string;
  valor: ValorApi;
  data: string;
  descricao: string | null;
  /** Só no dia do saldo informado da conta. Ausente: ao criar, vale não; ao editar, a API mantém a resposta gravada. */
  incluidoNoSaldoDaOrigem?: boolean;
  incluidoNoSaldoDoDestino?: boolean;
};

export type DadosEditarConta = {
  nome: string;
  instituicao: string | null;
};

/** Conta e tipo não mudam: para trocar, exclua e crie outro. */
export type DadosEditarLancamento = Omit<DadosNovoLancamento, 'contaId' | 'tipo'>;

/** Origem e destino não mudam; o valor é sempre positivo. */
export type DadosEditarTransferencia = Omit<
  DadosNovaTransferencia,
  'contaOrigemId' | 'contaDestinoId'
>;

const enviar = (metodo: string, dados: unknown): RequestInit => ({
  method: metodo,
  body: JSON.stringify(dados),
});

export async function listarContasArquivadas() {
  return validarResposta(z.array(esquemaConta), await api<unknown>(ROTAS_CONTAS.arquivadas));
}

export async function criarConta(dados: DadosNovaConta) {
  return validarResposta(
    esquemaConta,
    await api<unknown>(ROTAS_CONTAS.contas, enviar('POST', dados)),
  );
}

const esquemaLancamentosDeHoje = z.object({ quantidade: z.number().int(), total: esquemaValor });

export type LancamentosDeHoje = z.infer<typeof esquemaLancamentosDeHoje>;

/**
 * Os lançamentos de hoje que a correção vai tratar como já incluídos. Calculado pelo backend, com a mesma regra da
 * correção: o que uma correção anterior já incluiu não conta de novo.
 */
export async function buscarLancamentosDeHoje(contaId: string) {
  return validarResposta(
    esquemaLancamentosDeHoje,
    await api<unknown>(ROTAS_CONTAS.saldoHoje(contaId)),
  );
}

export async function corrigirSaldoDeHoje(contaId: string, saldoDeHoje: ValorApi) {
  const dados = await api<unknown>(ROTAS_CONTAS.saldoHoje(contaId), enviar('PUT', { saldoDeHoje }));
  return validarResposta(esquemaConta, dados);
}

export async function editarConta(contaId: string, dados: DadosEditarConta) {
  const resposta = await api<unknown>(ROTAS_CONTAS.conta(contaId), enviar('PUT', dados));
  return validarResposta(esquemaConta, resposta);
}

/** Só conta sem lançamentos além do saldo inicial; com histórico, a API responde 422. */
export async function excluirConta(contaId: string) {
  await api<void>(ROTAS_CONTAS.conta(contaId), { method: 'DELETE' });
}

export async function arquivarConta(contaId: string) {
  await api<void>(ROTAS_CONTAS.arquivar(contaId), { method: 'POST' });
}

export async function desarquivarConta(contaId: string) {
  await api<void>(ROTAS_CONTAS.desarquivar(contaId), { method: 'POST' });
}

export async function listarExtrato(contaId: string, mes: Mes) {
  const dados = await api<unknown>(ROTAS_LANCAMENTOS.extrato(contaId, mes));
  return validarResposta(z.array(esquemaLancamento), dados);
}

/** Receitas, despesas e transferências do mês de todas as contas, do mais novo para o mais antigo. */
export async function listarLancamentosDoMes(mes: Mes) {
  const dados = await api<unknown>(ROTAS_LANCAMENTOS.doMes(mes));
  return validarResposta(z.array(esquemaLancamentoDoMes), dados);
}

export async function criarLancamento(dados: DadosNovoLancamento) {
  const resposta = await api<unknown>(ROTAS_LANCAMENTOS.lancamentos, enviar('POST', dados));
  return validarResposta(esquemaLancamento, resposta);
}

export async function criarTransferencia(dados: DadosNovaTransferencia) {
  const resposta = await api<unknown>(ROTAS_LANCAMENTOS.transferencias, enviar('POST', dados));
  return validarResposta(esquemaTransferencia, resposta);
}

export async function editarLancamento(lancamentoId: string, dados: DadosEditarLancamento) {
  const resposta = await api<unknown>(
    ROTAS_LANCAMENTOS.lancamento(lancamentoId),
    enviar('PUT', dados),
  );
  return validarResposta(esquemaLancamento, resposta);
}

export async function excluirLancamento(lancamentoId: string) {
  await api<void>(ROTAS_LANCAMENTOS.lancamento(lancamentoId), { method: 'DELETE' });
}

export async function editarTransferencia(
  transferenciaId: string,
  dados: DadosEditarTransferencia,
) {
  const resposta = await api<unknown>(
    ROTAS_LANCAMENTOS.transferencia(transferenciaId),
    enviar('PUT', dados),
  );
  return validarResposta(esquemaTransferencia, resposta);
}

/** Apaga as duas linhas, nas duas contas. */
export async function excluirTransferencia(transferenciaId: string) {
  await api<void>(ROTAS_LANCAMENTOS.transferencia(transferenciaId), { method: 'DELETE' });
}

/** Só a categoria, sem mexer no resto. `null` é "Sem categoria". */
export async function trocarCategoria(lancamentoId: string, categoriaId: string | null) {
  const resposta = await api<unknown>(
    ROTAS_LANCAMENTOS.categoria(lancamentoId),
    enviar('PATCH', { categoriaId }),
  );
  return validarResposta(esquemaLancamento, resposta);
}
