/**
 * O que a tela Novo lançamento cria. Investimento é uma aplicação num produto (ADR 0030). Compra no
 * cartão não é lançamento de conta: vira um item da fatura (ADR 0027).
 */
export type OQueLancar = 'DESPESA' | 'RECEITA' | 'TRANSFERENCIA' | 'INVESTIMENTO' | 'COMPRA_CARTAO';

const O_QUE_LANCAR: OQueLancar[] = [
  'DESPESA',
  'RECEITA',
  'TRANSFERENCIA',
  'INVESTIMENTO',
  'COMPRA_CARTAO',
];

/** O que estava sendo lançado, guardado no `state` ao sair para criar uma conta ou um produto. Outra coisa qualquer vira undefined. */
export function oQueLancarDoEstado(estado: unknown): OQueLancar | undefined {
  if (typeof estado !== 'object' || estado === null || !('oQueLancar' in estado)) return undefined;
  return O_QUE_LANCAR.find((o) => o === estado.oQueLancar);
}
