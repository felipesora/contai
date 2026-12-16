import { z } from 'zod';
import { api } from '@/api/client';
import { ROTAS_CONTAS, ROTAS_LANCAMENTOS } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import type { ValorApi } from '@/lib/dinheiro';
import type { Mes } from '@/lib/mes';

// Dinheiro chega como string decimal ("4100.00"), nunca como número.
const esquemaValor = z.string().regex(/^-?\d+\.\d{2}$/);
const esquemaData = z.string().regex(/^\d{4}-\d{2}-\d{2}$/);

export const TIPOS_CONTA = ['CORRENTE', 'POUPANCA', 'DINHEIRO', 'INVESTIMENTO'] as const;

export const esquemaConta = z.object({
  id: z.string(),
  nome: z.string(),
  tipo: z.enum(TIPOS_CONTA),
  instituicao: z.string().nullable(),
  produto: z.string().nullable(),
  saldoInformado: esquemaValor,
  dataReferencia: esquemaData,
  arquivada: z.boolean(),
  saldoAtual: esquemaValor,
});

export const esquemaLancamento = z.object({
  id: z.string(),
  contaId: z.string(),
  tipo: z.enum(['RECEITA', 'DESPESA', 'TRANSFERENCIA', 'SALDO_INICIAL']),
  valor: esquemaValor,
  data: esquemaData,
  descricao: z.string().nullable(),
  transferenciaId: z.string().nullable(),
  incluidoNoSaldoInicial: z.boolean(),
});

const esquemaTransferencia = z.object({
  transferenciaId: z.string(),
  saida: esquemaLancamento,
  entrada: esquemaLancamento,
});

export type Conta = z.infer<typeof esquemaConta>;
export type TipoConta = Conta['tipo'];
export type Lancamento = z.infer<typeof esquemaLancamento>;
export type TipoLancamento = Lancamento['tipo'];

export type DadosNovaConta = {
  nome: string;
  tipo: TipoConta;
  instituicao: string | null;
  produto: string | null;
  saldoDeHoje: ValorApi;
};

export type DadosNovoLancamento = {
  contaId: string;
  tipo: 'RECEITA' | 'DESPESA';
  valor: ValorApi;
  data: string;
  descricao: string | null;
  incluidoNoSaldoInicial: boolean;
};

export type DadosNovaTransferencia = {
  contaOrigemId: string;
  contaDestinoId: string;
  valor: ValorApi;
  data: string;
  descricao: string | null;
};

const enviar = (metodo: string, dados: unknown): RequestInit => ({
  method: metodo,
  body: JSON.stringify(dados),
});

export async function listarContas() {
  return validarResposta(z.array(esquemaConta), await api<unknown>(ROTAS_CONTAS.contas));
}

export async function criarConta(dados: DadosNovaConta) {
  return validarResposta(
    esquemaConta,
    await api<unknown>(ROTAS_CONTAS.contas, enviar('POST', dados)),
  );
}

export async function corrigirSaldoDeHoje(contaId: string, saldoDeHoje: ValorApi) {
  const dados = await api<unknown>(ROTAS_CONTAS.saldoHoje(contaId), enviar('PUT', { saldoDeHoje }));
  return validarResposta(esquemaConta, dados);
}

export async function listarExtrato(contaId: string, mes: Mes) {
  const dados = await api<unknown>(ROTAS_LANCAMENTOS.extrato(contaId, mes));
  return validarResposta(z.array(esquemaLancamento), dados);
}

export async function criarLancamento(dados: DadosNovoLancamento) {
  const resposta = await api<unknown>(ROTAS_LANCAMENTOS.lancamentos, enviar('POST', dados));
  return validarResposta(esquemaLancamento, resposta);
}

export async function criarTransferencia(dados: DadosNovaTransferencia) {
  const resposta = await api<unknown>(ROTAS_LANCAMENTOS.transferencias, enviar('POST', dados));
  return validarResposta(esquemaTransferencia, resposta);
}
