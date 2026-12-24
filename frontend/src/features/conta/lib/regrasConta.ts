import type { Conta, TipoConta } from '@/api/contas';
import type { Movimentacao } from '@/components/dialogos/DialogoEditarMovimentacao';
import type { Lancamento, LancamentoDoMes } from '@/features/conta/api/contas';
import { ehNegativo, negar, paraCentavos, somar, type ValorApi } from '@/lib/dinheiro';
import { formatarData, formatarMoeda } from '@/lib/formatadores';
import { valoresOcultos } from '@/lib/valoresOcultos';

export const ROTULOS_TIPO_CONTA: Record<TipoConta, string> = {
  CORRENTE: 'Conta corrente',
  POUPANCA: 'Poupança',
  DINHEIRO: 'Dinheiro',
};

/** O dinheiro aplicado não está aqui: os investimentos não são contas. */
export function saldoDisponivel(contas: Conta[]): ValorApi {
  return somar(contas.map((c) => c.saldoAtual));
}

/**
 * Título da linha no extrato: a descrição; sem ela, a categoria, que diferencia uma despesa da outra; sem as duas, o
 * que o lançamento é.
 */
export function tituloDoLancamento(lancamento: Lancamento): string {
  if (lancamento.tipo === 'SALDO_INICIAL') return 'Saldo inicial';
  if (lancamento.descricao) return lancamento.descricao;
  if (lancamento.categoria) return lancamento.categoria.nome;
  return rotuloDoTipo(lancamento);
}

/**
 * O extrato vem da API do mais antigo para o mais novo. Na tela, fica como no app do banco: o mais novo no topo e, no
 * mesmo dia, o criado por último em cima. O saldo inicial é o ponto de partida e fica sempre no fim.
 */
export function ordenarExtrato(extrato: Lancamento[]): Lancamento[] {
  const invertido = [...extrato].reverse();
  return [
    ...invertido.filter((l) => l.tipo !== 'SALDO_INICIAL'),
    ...invertido.filter((l) => l.tipo === 'SALDO_INICIAL'),
  ];
}

const NOMES_DA_NATUREZA = { INVESTIMENTO: 'Investimento', RESGATE: 'Resgate' } as const;

/** Do extrato e da tela Lançamentos. Nula na transferência entre contas comuns e nos outros tipos. */
export const naturezaDaTransferencia = (item: Pick<Lancamento, 'natureza'>) =>
  item.natureza && NOMES_DA_NATUREZA[item.natureza];

/**
 * A aplicação ou o resgate de um item, para os diálogos do produto. Nulo quando não envolve produto. A transferência
 * antiga entre dois produtos vale como aplicação no de destino, que é o `produtoId` dela.
 */
export function movimentacaoDoItem(item: LancamentoDoMes): Movimentacao | null {
  if (!item.transferenciaId || !item.produtoId) return null;
  const { transferenciaId, valor, data, descricao, incluidoNoSaldoDaConta } = item;
  const comum = { transferenciaId, valor, data, descricao, incluidoNoSaldoDaConta };
  return item.natureza === 'RESGATE'
    ? { ...comum, tipo: 'RESGATE', conta: item.contaDestino, nomeDoProduto: item.conta.nome }
    : {
        ...comum,
        tipo: 'APLICACAO',
        conta: item.conta,
        nomeDoProduto: item.contaDestino?.nome ?? null,
      };
}

/** No extrato, a conta comum é sempre a dele. */
export function movimentacaoDoExtrato(
  lancamento: Lancamento,
  conta: Pick<Conta, 'id' | 'nome'>,
): Movimentacao | null {
  if (!lancamento.transferenciaId || !lancamento.produtoId) return null;
  const { transferenciaId, valor, data, descricao } = lancamento;
  const comum = {
    transferenciaId,
    data,
    descricao,
    conta,
    incluidoNoSaldoDaConta: lancamento.incluidoNoSaldoInicial,
    nomeDoProduto: lancamento.outraConta?.nome ?? null,
  };
  return ehNegativo(valor)
    ? { ...comum, tipo: 'APLICACAO', valor: negar(valor) }
    : { ...comum, tipo: 'RESGATE', valor };
}

/**
 * Selo da linha no extrato. A transferência diz a outra conta: "Transferência para Inter" na conta de
 * origem, "Transferência de Nubank" na de destino. Sem o nome, fica só o sentido, pelo sinal. Investimento e
 * resgate usam o mesmo nome da tela Lançamentos, com a seta no sentido do dinheiro.
 */
export function rotuloDoTipo(lancamento: Lancamento): string {
  switch (lancamento.tipo) {
    case 'RECEITA':
      return 'Receita';
    case 'DESPESA':
      return 'Despesa';
    case 'SALDO_INICIAL':
      return 'Saldo inicial';
    case 'PAGAMENTO_FATURA':
      return 'Pagamento de fatura';
    case 'TRANSFERENCIA': {
      const saiu = ehNegativo(lancamento.valor);
      const outra = lancamento.outraConta?.nome;
      if (!outra) return saiu ? 'Transferência enviada' : 'Transferência recebida';
      const natureza = naturezaDaTransferencia(lancamento);
      if (natureza) return `${natureza} ${saiu ? '→' : '←'} ${outra}`;
      return saiu ? `Transferência para ${outra}` : `Transferência de ${outra}`;
    }
  }
}

/**
 * O tipo na linha de baixo do extrato. Se o título já é o selo ("Investimento → Tesouro"), repetir a direção embaixo
 * só polui: fica o nome curto ("Investimento", "Transferência"), ou nada quando o título já é o próprio tipo.
 */
export function tipoNaLinhaDeBaixo(lancamento: Lancamento): string | null {
  const rotulo = rotuloDoTipo(lancamento);
  if (tituloDoLancamento(lancamento) !== rotulo) return rotulo;
  if (lancamento.tipo !== 'TRANSFERENCIA') return null;
  return naturezaDaTransferencia(lancamento) ?? 'Transferência';
}

/**
 * O saldo inicial é calculado para o total bater com o saldo que a pessoa informou (ADR 0022), e pode
 * sair negativo quando os lançamentos de antes da data de referência somam mais que esse saldo.
 * Negativo só é estranho se o saldo informado não for: quem está no cheque especial informa negativo.
 */
export function explicacaoDoSaldoInicial(
  saldoInicial: ValorApi,
  conta: Pick<Conta, 'saldoInformado' | 'dataReferencia'>,
): string[] {
  const textos = [
    `Calculado para bater com os ${formatarMoeda(conta.saldoInformado)} que você informou em ${formatarData(conta.dataReferencia)}.`,
  ];
  if (!valoresOcultos() && ehNegativo(saldoInicial) && !ehNegativo(conta.saldoInformado)) {
    textos.push(
      'Está negativo porque os lançamentos de antes dessa data somam mais do que o saldo informado. Veja se falta lançar algum gasto antigo ou se alguma data está errada.',
    );
  }
  return textos;
}

/**
 * A conta do card de saldo: o saldo informado mais o que foi lançado depois dele (ADR 0022). Sem isso, a pessoa vê
 * "informou R$ 2.000" e "saldo atual R$ 350" e não entende para onde foi a diferença. A diferença sai dos dois
 * saldos da conta, sem buscar os lançamentos: eles podem estar em vários meses.
 */
export function explicacaoDoSaldoAtual(
  conta: Pick<Conta, 'saldoInformado' | 'dataReferencia' | 'saldoAtual'>,
): string {
  const informado = `${formatarMoeda(conta.saldoInformado)} informados em ${formatarData(conta.dataReferencia)}`;
  const diferenca = somar([conta.saldoAtual, negar(conta.saldoInformado)]);
  // Com os valores ocultos, a conta não teria números, e o sinal dela ainda diria se a pessoa ganhou ou gastou
  if (valoresOcultos() || paraCentavos(diferenca) === 0n) {
    return `Você informou ${formatarMoeda(conta.saldoInformado)} em ${formatarData(conta.dataReferencia)}.`;
  }
  const sinal = ehNegativo(diferenca) ? '−' : '+';
  const semSinal = ehNegativo(diferenca) ? negar(diferenca) : diferenca;
  return `${informado} ${sinal} ${formatarMoeda(semSinal)} em lançamentos depois disso = ${formatarMoeda(conta.saldoAtual)}`;
}

export type TotaisDoMes = { receitas: ValorApi; despesas: ValorApi; diferenca: ValorApi };

/**
 * Totais da tela Lançamentos. Só receita e despesa entram: transferência e investimento não são ganho nem
 * gasto, só mudam o dinheiro de lugar. Lançamento de conta arquivada entra, como nos totais por categoria.
 * As despesas vêm negativas, então a diferença é a soma das duas.
 *
 * O pagamento de fatura é despesa. `compras` são as do cartão, só com uma categoria escolhida, quando o pagamento não
 * está na lista; o estorno é positivo e diminui as despesas.
 */
export function totaisDoMes(
  itens: LancamentoDoMes[],
  compras: { valor: ValorApi }[] = [],
): TotaisDoMes {
  const valoresDo = (tipo: LancamentoDoMes['tipo']) =>
    itens.filter((item) => item.tipo === tipo).map((item) => item.valor);
  const receitas = somar(valoresDo('RECEITA'));
  const despesas = somar([
    ...valoresDo('DESPESA'),
    ...valoresDo('PAGAMENTO_FATURA'),
    ...compras.map((c) => c.valor),
  ]);
  return { receitas, despesas, diferenca: somar([receitas, despesas]) };
}

/**
 * Quanto das despesas é pagamento de fatura, sem sinal. Sem essa linha, a pessoa não entende por que as despesas
 * passam do que ela gastou na conta.
 */
export function pagamentosDeFatura(itens: LancamentoDoMes[]): ValorApi {
  return negar(somar(itens.filter((i) => i.tipo === 'PAGAMENTO_FATURA').map((i) => i.valor)));
}

/** Título da linha na tela Lançamentos: a descrição, a categoria ou, sem as duas, o que o item é. */
export function tituloDoItemDoMes(item: LancamentoDoMes): string {
  if (item.descricao) return item.descricao;
  if (item.categoria) return item.categoria.nome;
  switch (item.tipo) {
    case 'RECEITA':
      return 'Receita';
    case 'DESPESA':
      return 'Despesa';
    case 'PAGAMENTO_FATURA':
      return 'Pagamento de fatura';
    case 'TRANSFERENCIA':
      return naturezaDaTransferencia(item) ?? 'Transferência';
  }
}

/** "Nubank" na receita e na despesa; "Nubank → Inter" na transferência. */
export function contasDoItem(item: LancamentoDoMes): string {
  return item.contaDestino ? `${item.conta.nome} → ${item.contaDestino.nome}` : item.conta.nome;
}

/** Conta arquivada é só para consulta; na transferência, basta uma das duas estar arquivada. */
export function itemSomenteConsulta(item: LancamentoDoMes): boolean {
  return item.conta.arquivada || item.contaDestino?.arquivada === true;
}

/**
 * Pagamento de fatura se exclui e paga de novo. Receita e despesa antigas de um produto só se excluem ou trocam de
 * categoria (ADR 0030).
 */
export function podeEditar({ tipo, produtoId }: Pick<Lancamento, 'tipo' | 'produtoId'>): boolean {
  if (tipo === 'PAGAMENTO_FATURA') return false;
  return tipo === 'TRANSFERENCIA' || produtoId === null;
}

export const avisoDoLancamento = (tipo: 'RECEITA' | 'DESPESA') =>
  tipo === 'RECEITA' ? 'Receita salva.' : 'Despesa salva.';

/** O aviso ao excluir um pagamento de fatura. */
export const AVISO_EXCLUIR_PAGAMENTO = 'A fatura volta a esperar o pagamento.';

/** Id do campo de uma linha: a tela leva o foco para ele quando a linha anterior some da lista. */
export const idDoCampoDeCategoria = (lancamentoId: string) => `categoria-${lancamentoId}`;
