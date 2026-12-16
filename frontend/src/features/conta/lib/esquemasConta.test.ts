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
    tipo: 'DESPESA',
    valor: '120,50',
    data: '2026-12-15',
    descricao: 'Luz',
    jaEstavaNoSaldo: 'nao',
  };

  it('aceita um lançamento válido', () => {
    expect(esquemaNovoLancamento.safeParse(valido).success).toBe(true);
  });

  it('recusa valor zero ou negativo: o sinal vem do tipo', () => {
    expect(erros(esquemaNovoLancamento.safeParse({ ...valido, valor: '0,00' }))).toEqual(['valor']);
    expect(erros(esquemaNovoLancamento.safeParse({ ...valido, valor: '-10' }))).toEqual(['valor']);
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
    });
    expect(erros(resultado)).toEqual(['contaDestinoId']);
  });
});
