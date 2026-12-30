import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaData, esquemaMes, esquemaValor } from '@/api/esquemas';
import { ROTAS_PAINEL } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import type { ValorApi } from '@/lib/dinheiro';

export const SITUACOES_DA_COMPRA = [
  'SEM_RENDA',
  'CONTA_NEGATIVA',
  'ESPERAR',
  'SO_MOSTRA',
  'RECOMENDA',
] as const;
export const IMPEDIMENTOS = ['SALDO', 'RENDA', 'LIMITE'] as const;
export const AVISOS_DA_COMPRA = [
  'POUCO_USO',
  'GASTO_BAIXO',
  'APERTADO',
  'RECEITA_ATRASADA',
] as const;

const esquemaOpcao = z.object({
  /** 0 é à vista; 1 é no cartão, em uma vez. */
  parcelas: z.number().int(),
  total: esquemaValor,
  /** Null à vista. */
  valorDaPrimeiraParcela: esquemaValor.nullable(),
  menorSaldo: esquemaValor,
  dataDoMenorSaldo: esquemaData,
  /** O que resta por dia até `sobraAte`. Nunca negativo. */
  sobraPorDia: esquemaValor,
  sobraAte: esquemaData,
  /** No mês mais pesado, com as parcelas que já existem. Null à vista. */
  percentualDaRenda: z.number().nullable(),
  /** Null se a compra cabe. */
  impedimento: z.enum(IMPEDIMENTOS).nullable(),
  apertada: z.boolean(),
  /** Até 6, a partir do atual. O menor saldo da opção pode cair depois do último. */
  meses: z.array(z.object({ mes: esquemaMes, menorSaldo: esquemaValor, data: esquemaData })),
});

/** Tudo positivo, menos os saldos e o limite, que podem ser negativos (ADR 0031). */
const esquemaPossoComprar = z.object({
  situacao: z.enum(SITUACOES_DA_COMPRA),
  /** As parcelas da opção escolhida. Null se nenhuma cabe. Em `SO_MOSTRA`, é a que a tela mostra, sem recomendar. */
  recomendada: z.number().int().nullable(),
  contaNegativaEm: esquemaData.nullable(),
  cabeAVistaEm: esquemaData.nullable(),
  avisos: z.array(z.enum(AVISOS_DA_COMPRA)),
  rendimentoParcelando: z.object({ parcelas: z.number().int(), valor: esquemaValor }).nullable(),
  /** À vista primeiro, e depois em ordem de parcelas. Vazia em `SEM_RENDA`. */
  opcoes: z.array(esquemaOpcao),
  considerado: z.object({
    saldoAtual: esquemaValor,
    rendaMensal: esquemaValor,
    despesasFixasMensais: esquemaValor,
    /** As de todos os cartões, no mês da primeira fatura em que a compra entraria. Null sem cartão. */
    parcelasExistentes: z.object({ mes: esquemaMes, valor: esquemaValor }).nullable(),
    /** Null sem cartão ou sem limite cadastrado. */
    limiteDisponivel: esquemaValor.nullable(),
    /** Null com menos de 30 dias de uso, em qualquer situação: aí as projeções não descontam esse gasto. */
    gastoDoDiaADiaMensal: esquemaValor.nullable(),
    diasDeUso: z.number().int(),
    diasConsiderados: z.number().int(),
  }),
});

export type OpcaoDePagamento = z.infer<typeof esquemaOpcao>;
export type RespostaDaCompra = z.infer<typeof esquemaPossoComprar>;

export type PedidoDeCompra = {
  valor: ValorApi;
  /** Null se a pessoa não informou desconto. */
  valorAVista: ValorApi | null;
  parcelasMaximas: number;
  /** Null sem cartão: a resposta só traz a opção à vista. */
  cartaoId: string | null;
};

/** Não grava nada. */
export async function buscarPossoComprar(pedido: PedidoDeCompra) {
  const parametros: Record<string, string> = {
    valor: pedido.valor,
    parcelasMaximas: String(pedido.parcelasMaximas),
  };
  if (pedido.valorAVista !== null) parametros.valorAVista = pedido.valorAVista;
  if (pedido.cartaoId !== null) parametros.cartaoId = pedido.cartaoId;
  return validarResposta(
    esquemaPossoComprar,
    await api<unknown>(ROTAS_PAINEL.possoComprar(parametros)),
  );
}
