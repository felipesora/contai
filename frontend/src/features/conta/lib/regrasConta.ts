import type { Conta, TipoConta } from '@/api/contas';
import type { Lancamento, LancamentoDoMes } from '@/features/conta/api/contas';
import { ehContaComum } from '@/lib/contaComum';
import { ehNegativo, negar, paraCentavos, somar, type ValorApi } from '@/lib/dinheiro';
import { formatarData, formatarMoeda } from '@/lib/formatadores';
import { valoresOcultos } from '@/lib/valoresOcultos';

export const ROTULOS_TIPO_CONTA: Record<TipoConta, string> = {
  CORRENTE: 'Conta corrente',
  POUPANCA: 'Poupança',
  DINHEIRO: 'Dinheiro',
  INVESTIMENTO: 'Investimento',
};

/** Saldo disponível: soma das contas, sem investimento (o dinheiro aplicado não está à mão). */
export function saldoDisponivel(contas: Conta[]): ValorApi {
  return somar(contas.filter(ehContaComum).map((c) => c.saldoAtual));
}

/**
 * Os tipos da conta do extrato e da outra conta da transferência. A linha do extrato não diz se a transferência é
 * investimento, então a tela descobre pelo tipo das contas; sem eles, fica "Transferência".
 */
export type TiposDasContas = {
  daConta: TipoConta;
  daOutra: (contaId: string) => TipoConta | undefined;
};

/**
 * Título da linha no extrato: a descrição; sem ela, a categoria, que diferencia uma despesa da outra; sem as duas, o
 * que o lançamento é.
 */
export function tituloDoLancamento(lancamento: Lancamento, tipos?: TiposDasContas): string {
  if (lancamento.tipo === 'SALDO_INICIAL') return 'Saldo inicial';
  if (lancamento.descricao) return lancamento.descricao;
  if (lancamento.categoria) return lancamento.categoria.nome;
  return rotuloDoTipo(lancamento, tipos);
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

type Natureza = 'Investimento' | 'Resgate';

/**
 * Investimento é o dinheiro que vai de conta comum para conta de investimento; resgate é a volta. É a mesma regra do
 * painel (MesesDoPainelUseCase). Entre duas contas do mesmo grupo, ou sem saber um dos tipos, é transferência comum.
 */
function naturezaEntre(
  origem: TipoConta | undefined,
  destino: TipoConta | undefined,
): Natureza | null {
  if (!origem || !destino) return null;
  if ((origem === 'INVESTIMENTO') === (destino === 'INVESTIMENTO')) return null;
  return destino === 'INVESTIMENTO' ? 'Investimento' : 'Resgate';
}

export const tipoDaConta = (contas: Conta[], id: string | undefined) =>
  contas.find((c) => c.id === id)?.tipo;

/** A natureza da linha do extrato, que só mostra um lado: o sinal diz se a conta é a origem ou o destino. */
export function naturezaDaTransferencia(
  lancamento: Lancamento,
  tipos: TiposDasContas | undefined,
): Natureza | null {
  const outra = lancamento.outraConta && tipos?.daOutra(lancamento.outraConta.id);
  if (!tipos || !outra) return null;
  return ehNegativo(lancamento.valor)
    ? naturezaEntre(tipos.daConta, outra)
    : naturezaEntre(outra, tipos.daConta);
}

/**
 * Selo da linha no extrato. A transferência diz a outra conta: "Transferência para Inter" na conta de
 * origem, "Transferência de Nubank" na de destino. Sem o nome, fica só o sentido, pelo sinal. Investimento e
 * resgate usam o mesmo nome da tela Lançamentos, com a seta no sentido do dinheiro.
 */
export function rotuloDoTipo(lancamento: Lancamento, tipos?: TiposDasContas): string {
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
      const natureza = naturezaDaTransferencia(lancamento, tipos);
      if (natureza) return `${natureza} ${saiu ? '→' : '←'} ${outra}`;
      return saiu ? `Transferência para ${outra}` : `Transferência de ${outra}`;
    }
  }
}

/**
 * O tipo na linha de baixo do extrato. Se o título já é o selo ("Investimento → Tesouro"), repetir a direção embaixo
 * só polui: fica o nome curto ("Investimento", "Transferência"), ou nada quando o título já é o próprio tipo.
 */
export function tipoNaLinhaDeBaixo(lancamento: Lancamento, tipos?: TiposDasContas): string | null {
  const rotulo = rotuloDoTipo(lancamento, tipos);
  if (tituloDoLancamento(lancamento, tipos) !== rotulo) return rotulo;
  if (lancamento.tipo !== 'TRANSFERENCIA') return null;
  return naturezaDaTransferencia(lancamento, tipos) ?? 'Transferência';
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

/**
 * A natureza do item na tela Lançamentos. A API só marca o investimento; o resgate sai do tipo das contas, e com uma
 * delas arquivada, fora de `contas`, continua transferência.
 */
export function naturezaDoItemDoMes(item: LancamentoDoMes, contas: Conta[]): Natureza | null {
  if (item.tipo !== 'TRANSFERENCIA') return null;
  if (item.investimento) return 'Investimento';
  return naturezaEntre(
    tipoDaConta(contas, item.conta.id),
    tipoDaConta(contas, item.contaDestino?.id),
  );
}

/** Título da linha na tela Lançamentos: a descrição, a categoria ou, sem as duas, o que o item é. */
export function tituloDoItemDoMes(item: LancamentoDoMes, contas: Conta[]): string {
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
      return naturezaDoItemDoMes(item, contas) ?? 'Transferência';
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
 * Pagamento de fatura se exclui e paga de novo. Receita e despesa antigas em conta de investimento só se excluem ou
 * trocam de categoria (ADR 0030).
 */
export function podeEditar(tipo: Lancamento['tipo'], daConta: TipoConta | undefined): boolean {
  if (tipo === 'PAGAMENTO_FATURA') return false;
  return tipo === 'TRANSFERENCIA' || daConta !== 'INVESTIMENTO';
}

/**
 * O que a tela Novo lançamento cria. Investimento é uma transferência para conta de investimento (ADR 0022). Compra no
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

/** O que estava sendo lançado, guardado no `state` ao sair para criar uma conta. Outra coisa qualquer vira undefined. */
export function oQueLancarDoEstado(estado: unknown): OQueLancar | undefined {
  if (typeof estado !== 'object' || estado === null || !('oQueLancar' in estado)) return undefined;
  return O_QUE_LANCAR.find((o) => o === estado.oQueLancar);
}

export type ModoTransferencia = 'transferencia' | 'investimento';

const ehInvestimento = (conta: Conta) => !ehContaComum(conta);

/** Na transferência, qualquer ativa nos dois lados. No investimento, sai de conta comum e vai para investimento. */
export function contasDaTransferencia(contas: Conta[], modo: ModoTransferencia) {
  return modo === 'investimento'
    ? { origem: contas.filter((c) => !ehInvestimento(c)), destino: contas.filter(ehInvestimento) }
    : { origem: contas, destino: contas };
}

export function avisoDaTransferencia(
  contas: Conta[],
  { contaOrigemId, contaDestinoId }: { contaOrigemId: string; contaDestinoId: string },
): string {
  const natureza = naturezaEntre(
    tipoDaConta(contas, contaOrigemId),
    tipoDaConta(contas, contaDestinoId),
  );
  return natureza ? `${natureza} salvo.` : 'Transferência salva.';
}

export const avisoDoLancamento = (tipo: 'RECEITA' | 'DESPESA') =>
  tipo === 'RECEITA' ? 'Receita salva.' : 'Despesa salva.';

export type ContaQueFalta = 'nenhuma' | 'segunda' | 'investimento' | 'comum' | 'comumParaLancar';

/** Qual conta falta para lançar, entre as ativas; null quando dá para lançar. */
export function contaQueFalta(contas: Conta[], oQueLancar: OQueLancar): ContaQueFalta | null {
  if (contas.length === 0) return 'nenhuma';
  if ((oQueLancar === 'DESPESA' || oQueLancar === 'RECEITA') && !contas.some(ehContaComum)) {
    return 'comumParaLancar';
  }
  if (oQueLancar === 'TRANSFERENCIA' && contas.length < 2) return 'segunda';
  if (oQueLancar === 'INVESTIMENTO') {
    const { origem, destino } = contasDaTransferencia(contas, 'investimento');
    if (destino.length === 0) return 'investimento';
    if (origem.length === 0) return 'comum';
  }
  return null;
}

/** O aviso ao excluir um pagamento de fatura. */
export const AVISO_EXCLUIR_PAGAMENTO = 'A fatura volta a esperar o pagamento.';

/** Id do campo de uma linha: a tela leva o foco para ele quando a linha anterior some da lista. */
export const idDoCampoDeCategoria = (lancamentoId: string) => `categoria-${lancamentoId}`;
