import type { Conta } from '@/api/contas';
import type { Lancamento } from '@/features/conta/api/contas';
import { contaFalsa, itemDoMesFalso, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import { formatarMoeda } from '@/lib/formatadores';
import {
  avisoDaTransferencia,
  contaQueFalta,
  contasDaTransferencia,
  contasDoItem,
  explicacaoDoSaldoAtual,
  explicacaoDoSaldoInicial,
  idDoCampoDeCategoria,
  itemSomenteConsulta,
  ordenarExtrato,
  podeEditar,
  pagamentosDeFatura,
  rotuloDoTipo,
  tipoNaLinhaDeBaixo,
  saldoDisponivel,
  tituloDoItemDoMes,
  tituloDoLancamento,
  totaisDoMes,
} from './regrasConta';

describe('saldoDisponivel', () => {
  it('soma as contas sem investimento e sem erro de ponto flutuante', () => {
    const contas: Conta[] = [
      contaFalsa({ saldoAtual: '0.10' }),
      contaFalsa({ tipo: 'POUPANCA', saldoAtual: '0.20' }),
      contaFalsa({ tipo: 'INVESTIMENTO', produto: 'CDB', saldoAtual: '5000.00' }),
      contaFalsa({ tipo: 'DINHEIRO', saldoAtual: '-50.00' }),
    ];
    expect(saldoDisponivel(contas)).toBe('-49.70');
  });

  it('sem contas é zero', () => {
    expect(saldoDisponivel([])).toBe('0.00');
  });
});

describe('tituloDoLancamento e rotuloDoTipo', () => {
  const linha = (dados: Partial<Lancamento>) => lancamentoFalso(dados);

  it('usa a descrição, ou o tipo quando não há descrição', () => {
    expect(tituloDoLancamento(linha({ descricao: 'Salário' }))).toBe('Salário');
    expect(tituloDoLancamento(linha({ tipo: 'DESPESA', valor: '-1.00', descricao: null }))).toBe(
      'Despesa',
    );
    expect(tituloDoLancamento(linha({ tipo: 'SALDO_INICIAL', descricao: 'Saldo inicial' }))).toBe(
      'Saldo inicial',
    );
  });

  it('transferência sem o nome da outra conta diz só o sentido, pelo sinal', () => {
    expect(rotuloDoTipo(linha({ tipo: 'TRANSFERENCIA', valor: '-300.00' }))).toBe(
      'Transferência enviada',
    );
    expect(rotuloDoTipo(linha({ tipo: 'TRANSFERENCIA', valor: '300.00' }))).toBe(
      'Transferência recebida',
    );
  });
});

describe('transferência com a outra conta', () => {
  const transferencia = (valor: string, descricao: string | null = null) =>
    lancamentoFalso({
      tipo: 'TRANSFERENCIA',
      valor,
      descricao,
      transferenciaId: 't-1',
      outraConta: { id: 'c-2', nome: 'Inter' },
    });

  it('na origem diz "para", no destino diz "de"', () => {
    expect(rotuloDoTipo(transferencia('-300.00'))).toBe('Transferência para Inter');
    expect(rotuloDoTipo(transferencia('300.00'))).toBe('Transferência de Inter');
  });

  it('sem descrição, o título também diz a outra conta; com descrição, mantém a descrição', () => {
    expect(tituloDoLancamento(transferencia('-300.00'))).toBe('Transferência para Inter');
    expect(tituloDoLancamento(transferencia('-300.00', 'Reserva'))).toBe('Reserva');
  });
});

describe('investimento e resgate no extrato', () => {
  const transferencia = (valor: string) =>
    lancamentoFalso({
      tipo: 'TRANSFERENCIA',
      valor,
      descricao: null,
      transferenciaId: 't-1',
      outraConta: { id: 'c-2', nome: 'Reserva' },
    });
  const tipos = (daConta: Conta['tipo'], daOutra: Conta['tipo'] | undefined) => ({
    daConta,
    daOutra: () => daOutra,
  });

  it('na conta comum, a ida para o investimento é investimento e a volta é resgate', () => {
    expect(rotuloDoTipo(transferencia('-300.00'), tipos('CORRENTE', 'INVESTIMENTO'))).toBe(
      'Investimento → Reserva',
    );
    expect(rotuloDoTipo(transferencia('300.00'), tipos('CORRENTE', 'INVESTIMENTO'))).toBe(
      'Resgate ← Reserva',
    );
  });

  it('na conta de investimento, o mesmo dinheiro tem o mesmo nome', () => {
    expect(rotuloDoTipo(transferencia('300.00'), tipos('INVESTIMENTO', 'CORRENTE'))).toBe(
      'Investimento ← Reserva',
    );
    expect(rotuloDoTipo(transferencia('-300.00'), tipos('INVESTIMENTO', 'CORRENTE'))).toBe(
      'Resgate → Reserva',
    );
  });

  it('entre contas do mesmo grupo, ou sem saber o tipo da outra, é transferência comum', () => {
    expect(rotuloDoTipo(transferencia('-300.00'), tipos('CORRENTE', 'POUPANCA'))).toBe(
      'Transferência para Reserva',
    );
    expect(rotuloDoTipo(transferencia('-300.00'), tipos('INVESTIMENTO', 'INVESTIMENTO'))).toBe(
      'Transferência para Reserva',
    );
    expect(rotuloDoTipo(transferencia('-300.00'), tipos('CORRENTE', undefined))).toBe(
      'Transferência para Reserva',
    );
  });

  it('sem descrição, o título também diz investimento', () => {
    expect(tituloDoLancamento(transferencia('-300.00'), tipos('CORRENTE', 'INVESTIMENTO'))).toBe(
      'Investimento → Reserva',
    );
  });
});

describe('explicacaoDoSaldoAtual', () => {
  const conta = (saldoAtual: string) => ({
    saldoInformado: '2000.00',
    dataReferencia: '2026-12-21',
    saldoAtual,
  });

  it('mostra a conta quando os lançamentos depois do saldo informado descontam', () => {
    expect(explicacaoDoSaldoAtual(conta('350.00'))).toBe(
      `${formatarMoeda('2000.00')} informados em 21/12/2026 − ${formatarMoeda('1650.00')} em lançamentos depois disso = ${formatarMoeda('350.00')}`,
    );
  });

  it('mostra a conta quando somam, e quando o saldo fica negativo', () => {
    expect(explicacaoDoSaldoAtual(conta('2500.00'))).toContain(
      `+ ${formatarMoeda('500.00')} em lançamentos`,
    );
    expect(explicacaoDoSaldoAtual(conta('-100.50'))).toContain(
      `− ${formatarMoeda('2100.50')} em lançamentos depois disso = ${formatarMoeda('-100.50')}`,
    );
  });

  it('sem diferença, diz só o que foi informado', () => {
    expect(explicacaoDoSaldoAtual(conta('2000.00'))).toBe(
      `Você informou ${formatarMoeda('2000.00')} em 21/12/2026.`,
    );
  });
});

describe('título sem descrição', () => {
  const mercado = { id: 'cat-m', nome: 'Mercado' };

  it('no extrato e na tela Lançamentos, usa a categoria antes do tipo', () => {
    expect(
      tituloDoLancamento(lancamentoFalso({ tipo: 'DESPESA', descricao: null, categoria: mercado })),
    ).toBe('Mercado');
    expect(tituloDoItemDoMes(itemDoMesFalso({ descricao: null, categoria: mercado }), [])).toBe(
      'Mercado',
    );
    expect(tituloDoItemDoMes(itemDoMesFalso({ descricao: null, categoria: null }), [])).toBe(
      'Receita',
    );
    expect(tituloDoItemDoMes(itemDoMesFalso({ descricao: 'Feira', categoria: mercado }), [])).toBe(
      'Feira',
    );
  });
});

describe('ordenarExtrato', () => {
  it('o mais novo primeiro, e o saldo inicial sempre no fim', () => {
    // Como a API manda: data e criação crescentes
    const extrato = [
      lancamentoFalso({ id: 'si', tipo: 'SALDO_INICIAL', data: '2026-12-10' }),
      lancamentoFalso({ id: 'a', data: '2026-12-10' }),
      lancamentoFalso({ id: 'b', data: '2026-12-10' }),
      lancamentoFalso({ id: 'c', data: '2026-12-12' }),
    ];
    expect(ordenarExtrato(extrato).map((l) => l.id)).toEqual(['c', 'b', 'a', 'si']);
    expect(extrato.map((l) => l.id)).toEqual(['si', 'a', 'b', 'c']);
  });
});

describe('pagamentosDeFatura', () => {
  it('soma os pagamentos de fatura, sem sinal; sem pagamento, é zero', () => {
    const itens = [
      itemDoMesFalso({ id: '1', tipo: 'PAGAMENTO_FATURA', valor: '-740.00' }),
      itemDoMesFalso({ id: '2', tipo: 'PAGAMENTO_FATURA', valor: '-10.30' }),
      itemDoMesFalso({ id: '3', tipo: 'DESPESA', valor: '-300.00' }),
    ];
    expect(pagamentosDeFatura(itens)).toBe('750.30');
    expect(pagamentosDeFatura([])).toBe('0.00');
  });
});

// ---------- tela Lançamentos (#137) ----------

const nubank = { id: 'c-1', nome: 'Nubank', arquivada: false };
const inter = { id: 'c-2', nome: 'Inter', arquivada: false };
const tesouro = { id: 'c-3', nome: 'Tesouro', arquivada: false };

describe('totaisDoMes', () => {
  it('soma receitas e despesas, sem transferência nem investimento, e com conta arquivada', () => {
    const totais = totaisDoMes([
      itemDoMesFalso({ tipo: 'RECEITA', valor: '4000.00' }),
      itemDoMesFalso({ tipo: 'RECEITA', valor: '0.10' }),
      itemDoMesFalso({ tipo: 'DESPESA', valor: '-0.20' }),
      itemDoMesFalso({
        tipo: 'DESPESA',
        valor: '-120.50',
        conta: { id: 'c-9', nome: 'Antiga', arquivada: true },
      }),
      itemDoMesFalso({ tipo: 'TRANSFERENCIA', valor: '300.00', contaDestino: inter }),
      itemDoMesFalso({
        tipo: 'TRANSFERENCIA',
        investimento: true,
        valor: '500.00',
        contaDestino: tesouro,
      }),
    ]);

    expect(totais).toEqual({ receitas: '4000.10', despesas: '-120.70', diferenca: '3879.40' });
  });

  it('sem receita nem despesa dá zero', () => {
    expect(totaisDoMes([])).toEqual({ receitas: '0.00', despesas: '0.00', diferenca: '0.00' });
  });
});

describe('tituloDoItemDoMes', () => {
  it('usa a descrição quando tem', () => {
    expect(tituloDoItemDoMes(itemDoMesFalso({ descricao: 'Feira' }), [])).toBe('Feira');
  });

  it('sem descrição, diz o que o item é', () => {
    const sem = { descricao: null };
    expect(tituloDoItemDoMes(itemDoMesFalso({ ...sem, tipo: 'RECEITA' }), [])).toBe('Receita');
    expect(tituloDoItemDoMes(itemDoMesFalso({ ...sem, tipo: 'DESPESA' }), [])).toBe('Despesa');
    expect(
      tituloDoItemDoMes(itemDoMesFalso({ ...sem, tipo: 'TRANSFERENCIA', contaDestino: inter }), []),
    ).toBe('Transferência');
    expect(
      tituloDoItemDoMes(
        itemDoMesFalso({
          ...sem,
          tipo: 'TRANSFERENCIA',
          investimento: true,
          contaDestino: tesouro,
        }),
        [],
      ),
    ).toBe('Investimento');
  });
});

describe('resgate na tela Lançamentos', () => {
  const contas = [
    contaFalsa({ id: 'comum' }),
    contaFalsa({ id: 'outra', tipo: 'POUPANCA' }),
    contaFalsa({ id: 'cdb', tipo: 'INVESTIMENTO', produto: 'CDB' }),
    contaFalsa({ id: 'lci', tipo: 'INVESTIMENTO', produto: 'LCI' }),
  ];
  const de = (origem: string, destino: string, descricao: string | null = null) =>
    itemDoMesFalso({
      tipo: 'TRANSFERENCIA',
      categoria: null,
      descricao,
      conta: { id: origem, nome: origem, arquivada: false },
      contaDestino: { id: destino, nome: destino, arquivada: false },
    });

  it.each([
    ['cdb', 'comum', 'Resgate'],
    ['comum', 'outra', 'Transferência'],
    ['cdb', 'lci', 'Transferência'],
    // Arquivada não vem entre as contas ativas, e o tipo dela não é conhecido
    ['arquivada', 'comum', 'Transferência'],
    ['cdb', 'arquivada', 'Transferência'],
  ])('de %s para %s: %s', (origem, destino, titulo) => {
    expect(tituloDoItemDoMes(de(origem, destino), contas)).toBe(titulo);
  });

  it('a descrição continua sendo o título', () => {
    expect(tituloDoItemDoMes(de('cdb', 'comum', 'Reforma'), contas)).toBe('Reforma');
  });
});

describe('contasDoItem e itemSomenteConsulta', () => {
  it('receita e despesa mostram a conta; a transferência, origem → destino', () => {
    expect(contasDoItem(itemDoMesFalso({ conta: nubank }))).toBe('Nubank');
    expect(
      contasDoItem(itemDoMesFalso({ tipo: 'TRANSFERENCIA', conta: nubank, contaDestino: inter })),
    ).toBe('Nubank → Inter');
  });

  it('fica só para consulta se a conta, ou qualquer uma das duas da transferência, está arquivada', () => {
    const arquivada = { ...inter, arquivada: true };
    expect(itemSomenteConsulta(itemDoMesFalso({ conta: nubank }))).toBe(false);
    expect(itemSomenteConsulta(itemDoMesFalso({ conta: arquivada }))).toBe(true);
    expect(
      itemSomenteConsulta(
        itemDoMesFalso({ tipo: 'TRANSFERENCIA', conta: nubank, contaDestino: inter }),
      ),
    ).toBe(false);
    expect(
      itemSomenteConsulta(
        itemDoMesFalso({ tipo: 'TRANSFERENCIA', conta: nubank, contaDestino: arquivada }),
      ),
    ).toBe(true);
    expect(
      itemSomenteConsulta(
        itemDoMesFalso({ tipo: 'TRANSFERENCIA', conta: arquivada, contaDestino: nubank }),
      ),
    ).toBe(true);
  });
});

// ---------- Novo lançamento pela tela Lançamentos (#139) ----------

describe('contasDaTransferencia e contaQueFalta', () => {
  const corrente = contaFalsa({ id: 'c-1', tipo: 'CORRENTE' });
  const dinheiro = contaFalsa({ id: 'c-2', tipo: 'DINHEIRO' });
  const cdb = contaFalsa({ id: 'c-3', tipo: 'INVESTIMENTO' });
  const ids = (contas: Conta[]) => contas.map((c) => c.id);

  it('transferência: qualquer ativa dos dois lados; investimento: de comum para investimento', () => {
    const contas = [corrente, dinheiro, cdb];
    const transferencia = contasDaTransferencia(contas, 'transferencia');
    expect(ids(transferencia.origem)).toEqual(['c-1', 'c-2', 'c-3']);
    expect(ids(transferencia.destino)).toEqual(['c-1', 'c-2', 'c-3']);

    const investimento = contasDaTransferencia(contas, 'investimento');
    expect(ids(investimento.origem)).toEqual(['c-1', 'c-2']);
    expect(ids(investimento.destino)).toEqual(['c-3']);
  });

  it('diz qual conta falta para cada opção', () => {
    expect(contaQueFalta([], 'DESPESA')).toBe('nenhuma');
    expect(contaQueFalta([], 'INVESTIMENTO')).toBe('nenhuma');
    expect(contaQueFalta([corrente], 'DESPESA')).toBeNull();
    expect(contaQueFalta([cdb], 'RECEITA')).toBe('comumParaLancar');
    expect(contaQueFalta([cdb], 'DESPESA')).toBe('comumParaLancar');
    expect(contaQueFalta([corrente, cdb], 'DESPESA')).toBeNull();
    expect(contaQueFalta([corrente], 'TRANSFERENCIA')).toBe('segunda');
    expect(contaQueFalta([corrente, cdb], 'TRANSFERENCIA')).toBeNull();
    expect(contaQueFalta([corrente, dinheiro], 'INVESTIMENTO')).toBe('investimento');
    expect(contaQueFalta([cdb], 'INVESTIMENTO')).toBe('comum');
    expect(
      contaQueFalta([cdb, contaFalsa({ id: 'c-4', tipo: 'INVESTIMENTO' })], 'INVESTIMENTO'),
    ).toBe('comum');
    expect(contaQueFalta([corrente, cdb], 'INVESTIMENTO')).toBeNull();
  });
});

// ---------- Categoria na lista de Lançamentos (#140) ----------

describe('idDoCampoDeCategoria', () => {
  it('o id do campo de cada linha é único por lançamento', () => {
    expect(idDoCampoDeCategoria('l-1')).toBe('categoria-l-1');
  });
});

describe('explicacaoDoSaldoInicial', () => {
  const informado = (saldoInformado: string) => ({ saldoInformado, dataReferencia: '2026-12-19' });
  const calculado = (valor: string) =>
    `Calculado para bater com os ${formatarMoeda(valor)} que você informou em 19/12/2026.`;
  const negativo = expect.stringMatching(
    /^Está negativo porque os lançamentos de antes dessa data/,
  );

  it('saldo inicial positivo: só diz de onde vem', () => {
    expect(explicacaoDoSaldoInicial('100.00', informado('1000.00'))).toEqual([
      calculado('1000.00'),
    ]);
  });

  it('negativo com saldo informado positivo ou zero: explica o negativo', () => {
    expect(explicacaoDoSaldoInicial('-4000.00', informado('1000.00'))).toEqual([
      calculado('1000.00'),
      negativo,
    ]);
    expect(explicacaoDoSaldoInicial('-10.00', informado('0.00'))).toEqual([
      calculado('0.00'),
      negativo,
    ]);
  });

  it('negativo com saldo informado negativo (cheque especial): só diz de onde vem', () => {
    expect(explicacaoDoSaldoInicial('-500.00', informado('-300.00'))).toEqual([
      calculado('-300.00'),
    ]);
  });
});

describe('tipoNaLinhaDeBaixo', () => {
  const investimento = { daConta: 'CORRENTE' as const, daOutra: () => 'INVESTIMENTO' as const };
  const aplicacao = lancamentoFalso({
    tipo: 'TRANSFERENCIA',
    descricao: null,
    categoria: null,
    valor: '-500.00',
    outraConta: { id: 'c-9', nome: 'Tesouro' },
  });

  it('se o título já diz a direção, embaixo fica só o tipo', () => {
    expect(tituloDoLancamento(aplicacao, investimento)).toBe('Investimento → Tesouro');
    expect(tipoNaLinhaDeBaixo(aplicacao, investimento)).toBe('Investimento');
    expect(tipoNaLinhaDeBaixo(aplicacao)).toBe('Transferência');
  });

  it('com descrição, a direção vai para a linha de baixo', () => {
    expect(tipoNaLinhaDeBaixo({ ...aplicacao, descricao: 'Reserva' }, investimento)).toBe(
      'Investimento → Tesouro',
    );
  });

  it('receita sem descrição nem categoria não repete "Receita"', () => {
    const receita = lancamentoFalso({ descricao: null, categoria: null, valor: '10.00' });
    expect(tipoNaLinhaDeBaixo(receita)).toBeNull();
    expect(tipoNaLinhaDeBaixo({ ...receita, descricao: 'Freela' })).toBe('Receita');
  });
});

describe('avisoDaTransferencia', () => {
  const contas = [
    contaFalsa({ id: 'comum' }),
    contaFalsa({ id: 'outra', tipo: 'POUPANCA' }),
    contaFalsa({ id: 'cdb', tipo: 'INVESTIMENTO', produto: 'CDB' }),
    contaFalsa({ id: 'lci', tipo: 'INVESTIMENTO', produto: 'LCI' }),
  ];

  it.each([
    ['comum', 'cdb', 'Investimento salvo.'],
    ['comum', 'outra', 'Transferência salva.'],
    ['cdb', 'comum', 'Resgate salvo.'],
    ['cdb', 'lci', 'Transferência salva.'],
  ])('de %s para %s: %s', (contaOrigemId, contaDestinoId, aviso) => {
    expect(avisoDaTransferencia(contas, { contaOrigemId, contaDestinoId })).toBe(aviso);
  });
});

describe('podeEditar', () => {
  it.each([
    ['RECEITA', 'CORRENTE', true],
    ['DESPESA', 'DINHEIRO', true],
    ['RECEITA', 'INVESTIMENTO', false],
    ['DESPESA', 'INVESTIMENTO', false],
    ['TRANSFERENCIA', 'INVESTIMENTO', true],
    ['PAGAMENTO_FATURA', 'CORRENTE', false],
    // Conta arquivada ou lista ainda carregando
    ['DESPESA', undefined, true],
  ] as const)('%s em conta %s: %s', (tipo, conta, esperado) => {
    expect(podeEditar(tipo, conta)).toBe(esperado);
  });
});
