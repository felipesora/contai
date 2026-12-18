import type { Categoria } from '@/api/categorias';
import type { Conta, Lancamento } from '@/features/conta/api/contas';
import { contaFalsa, itemDoMesFalso, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import {
  contaQueFalta,
  contasDaTransferencia,
  contasDoItem,
  idDoCampoDeCategoria,
  itemSomenteConsulta,
  opcoesDeCategoriaDoLancamento,
  perguntaMesmoDia,
  posicaoNaReferencia,
  rotuloDoTipo,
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

describe('posicaoNaReferencia', () => {
  it('compara a data do lançamento com a data de referência', () => {
    expect(posicaoNaReferencia('2026-12-05', '2026-12-15')).toBe('antes');
    expect(posicaoNaReferencia('2026-12-15', '2026-12-15')).toBe('mesmoDia');
    expect(posicaoNaReferencia('2027-01-02', '2026-12-15')).toBe('depois');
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

describe('perguntaMesmoDia', () => {
  it('diz o dia em que o saldo foi informado, e não "hoje"', () => {
    expect(perguntaMesmoDia('2026-12-05')).toBe(
      'Esse valor já estava no saldo que você informou em 05/12/2026?',
    );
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
    expect(tituloDoItemDoMes(itemDoMesFalso({ descricao: 'Feira' }))).toBe('Feira');
  });

  it('sem descrição, diz o que o item é', () => {
    const sem = { descricao: null };
    expect(tituloDoItemDoMes(itemDoMesFalso({ ...sem, tipo: 'RECEITA' }))).toBe('Receita');
    expect(tituloDoItemDoMes(itemDoMesFalso({ ...sem, tipo: 'DESPESA' }))).toBe('Despesa');
    expect(
      tituloDoItemDoMes(itemDoMesFalso({ ...sem, tipo: 'TRANSFERENCIA', contaDestino: inter })),
    ).toBe('Transferência');
    expect(
      tituloDoItemDoMes(
        itemDoMesFalso({
          ...sem,
          tipo: 'TRANSFERENCIA',
          investimento: true,
          contaDestino: tesouro,
        }),
      ),
    ).toBe('Investimento');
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
    expect(contaQueFalta([cdb], 'RECEITA')).toBeNull();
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

describe('opcoesDeCategoriaDoLancamento', () => {
  const ativas: Categoria[] = [
    { id: 'cat-m', nome: 'Mercado', tipo: 'DESPESA', arquivada: false },
    { id: 'cat-t', nome: 'Trabalho', tipo: 'RECEITA', arquivada: false },
  ];

  it('"Sem categoria" e as ativas do mesmo tipo', () => {
    expect(opcoesDeCategoriaDoLancamento('DESPESA', ativas, null)).toEqual([
      { valor: '', rotulo: 'Sem categoria' },
      { valor: 'cat-m', rotulo: 'Mercado' },
    ]);
  });

  it('a atual fora das ativas é arquivada; sem a lista, aparece só com o nome', () => {
    const bicos = { id: 'cat-b', nome: 'Bicos' };
    expect(opcoesDeCategoriaDoLancamento('RECEITA', ativas, bicos)).toEqual([
      { valor: '', rotulo: 'Sem categoria' },
      { valor: 'cat-b', rotulo: 'Bicos (arquivada)' },
      { valor: 'cat-t', rotulo: 'Trabalho' },
    ]);
    expect(opcoesDeCategoriaDoLancamento('RECEITA', undefined, bicos)).toEqual([
      { valor: '', rotulo: 'Sem categoria' },
      { valor: 'cat-b', rotulo: 'Bicos' },
    ]);
  });

  it('o id do campo de cada linha é único por lançamento', () => {
    expect(idDoCampoDeCategoria('l-1')).toBe('categoria-l-1');
  });
});
