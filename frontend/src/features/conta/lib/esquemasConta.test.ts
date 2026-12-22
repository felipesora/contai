import { DATA_FUTURA, DATA_FUTURA_DO_LANCAMENTO } from '@/lib/esquemasDeCampo';
import { esquemaNovaConta, esquemaNovaTransferencia, esquemaNovoLancamento } from './esquemasConta';

const erros = (resultado: { success: boolean; error?: { issues: { path: PropertyKey[] }[] } }) =>
  resultado.error?.issues.map((i) => i.path.join('.')) ?? [];

describe('esquemaNovaConta', () => {
  const valida = {
    nome: 'Nubank',
    tipo: 'CORRENTE',
    instituicao: '',
    produto: '',
    saldoDeHoje: '4.100,00',
  };

  it('aceita uma conta com o saldo de hoje', () => {
    expect(esquemaNovaConta.safeParse(valida).success).toBe(true);
  });

  it('aceita saldo negativo (cheque especial)', () => {
    expect(esquemaNovaConta.safeParse({ ...valida, saldoDeHoje: '-200,00' }).success).toBe(true);
  });

  it('exige produto para investimento', () => {
    expect(erros(esquemaNovaConta.safeParse({ ...valida, tipo: 'INVESTIMENTO' }))).toEqual([
      'produto',
    ]);
  });

  it('recusa valor que não é dinheiro', () => {
    expect(erros(esquemaNovaConta.safeParse({ ...valida, saldoDeHoje: '41,000' }))).toEqual([
      'saldoDeHoje',
    ]);
  });
});

describe('esquemaNovoLancamento', () => {
  const valido = {
    contaId: 'c-1',
    tipo: 'DESPESA',
    valor: '120,50',
    data: '2026-12-15',
    descricao: 'Luz',
    categoriaId: '',
    jaEstavaNoSaldo: 'nao',
  };

  it('aceita um lançamento válido', () => {
    expect(esquemaNovoLancamento.safeParse(valido).success).toBe(true);
  });

  it('recusa valor zero ou negativo: o sinal vem do tipo', () => {
    expect(erros(esquemaNovoLancamento.safeParse({ ...valido, valor: '0,00' }))).toEqual(['valor']);
    expect(erros(esquemaNovoLancamento.safeParse({ ...valido, valor: '-10' }))).toEqual(['valor']);
  });

  it('exige a conta', () => {
    expect(erros(esquemaNovoLancamento.safeParse({ ...valido, contaId: '' }))).toEqual(['contaId']);
  });
});

describe('esquemaNovaTransferencia', () => {
  it('exige contas diferentes', () => {
    const resultado = esquemaNovaTransferencia.safeParse({
      contaOrigemId: 'c-1',
      contaDestinoId: 'c-1',
      valor: '10',
      data: '2026-12-15',
      descricao: '',
      jaSaiuDaOrigem: 'nao',
      jaEntrouNoDestino: 'nao',
    });
    expect(erros(resultado)).toEqual(['contaDestinoId']);
  });
});

describe('data do lançamento e da transferência', () => {
  // 15/12/2026 às 23h no fuso do navegador: hoje ainda é 15, amanhã é 16
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 11, 15, 23, 0));
  });
  afterEach(() => vi.useRealTimers());

  const lancamento = (data: string) =>
    esquemaNovoLancamento.safeParse({
      contaId: 'c-1',
      tipo: 'DESPESA',
      valor: '10',
      data,
      descricao: '',
      categoriaId: '',
      jaEstavaNoSaldo: 'nao',
    });
  const transferencia = (data: string) =>
    esquemaNovaTransferencia.safeParse({
      contaOrigemId: 'c-1',
      contaDestinoId: 'c-2',
      valor: '10',
      data,
      descricao: '',
      jaSaiuDaOrigem: 'nao',
      jaEntrouNoDestino: 'nao',
    });

  it.each([
    ['lançamento', lancamento],
    ['transferência', transferencia],
  ])('%s aceita hoje e o passado', (_, validar) => {
    expect(validar('2026-12-15').success).toBe(true);
    expect(validar('2020-01-05').success).toBe(true);
  });

  it.each([
    ['lançamento', lancamento, DATA_FUTURA_DO_LANCAMENTO],
    ['transferência', transferencia, DATA_FUTURA],
  ])('%s recusa data depois de hoje', (_, validar, mensagem) => {
    for (const data of ['2026-12-16', '2027-01-15']) {
      const resultado = validar(data);
      expect(erros(resultado)).toEqual(['data']);
      expect(resultado.error?.issues[0].message).toBe(mensagem);
    }
  });
});
