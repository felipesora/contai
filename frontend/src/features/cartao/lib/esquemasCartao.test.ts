import {
  esquemaCartaoForm,
  paraCriar,
  parametrosDasDatas,
  tipoDoOutro,
  type FormCartao,
} from './esquemasCartao';

const valido: FormCartao = {
  nome: 'Nubank',
  tipoFechamento: 'DIA_FIXO',
  numeroFechamento: '10',
  tipoVencimento: 'DIA_FIXO',
  numeroVencimento: '17',
  contaId: 'c-1',
  limite: '',
  iniciais: {},
  parcelas: [],
};
const JANEIRO = [{ mesReferencia: '2027-01' as const, situacao: 'ABERTA' as const }];

const erros = (dados: Partial<FormCartao>) => {
  const resultado = esquemaCartaoForm(JANEIRO).safeParse({ ...valido, ...dados });
  return resultado.success
    ? {}
    : Object.fromEntries(resultado.error.issues.map((i) => [i.path.join('.'), i.message]));
};

describe('esquemaCartaoForm', () => {
  it('aceita um formulário completo, sem limite e sem valores iniciais', () => {
    expect(erros({})).toEqual({});
  });

  it('recusa fechar e vencer no mesmo dia; o último dia conta como 31', () => {
    const mensagem = 'O cartão não pode fechar e vencer no mesmo dia.';
    expect(erros({ numeroVencimento: '10' })).toEqual({ numeroVencimento: mensagem });
    expect(
      erros({ numeroFechamento: '31', tipoVencimento: 'ULTIMO_DIA', numeroVencimento: '' }),
    ).toEqual({ numeroVencimento: mensagem });
  });

  it('limite zero é recusado', () => {
    expect(erros({ limite: '0' })).toEqual({
      limite: 'O limite precisa ser maior que zero. Sem limite, deixe vazio.',
    });
  });

  it('confere o valor inicial só das faturas que a tela mostra', () => {
    expect(erros({ iniciais: { '2027-01': 'abc' } })).toEqual({
      'iniciais.2027-01': 'Informe um valor como 4.100,00.',
    });
    expect(erros({ iniciais: { '2026-11': 'abc' } })).toEqual({});
  });

  it('parceladas: não pode sobrar nada para criar, e precisa das datas', () => {
    const quitada = {
      descricao: '',
      valorTotal: '300',
      parcelas: '3',
      pagas: '2',
      incluida: 'SIM' as const,
    };
    const comValor = { iniciais: { '2027-01': '100' }, parcelas: [quitada] };
    expect(erros(comValor)).toEqual({
      'parcelas.0.pagas': 'Confira quantas você já pagou, ou remova esta compra.',
    });
    // Com zero na fatura, a pergunta não aparece, e o "Sim" guardado não vale
    expect(erros({ parcelas: [quitada] })).toEqual({});
    expect(esquemaCartaoForm([]).safeParse({ ...valido, parcelas: [quitada] }).success).toBe(false);
    expect(esquemaCartaoForm([]).safeParse(valido).success).toBe(true);
  });
});

describe('paraCriar', () => {
  it('não envia valor zero, vazio, nem o de um mês que não está mais na tela', () => {
    const iniciais = { '2026-11': '99,00', '2026-12': '0,00', '2027-01': '1.234,56' };
    const faturas = [
      { mesReferencia: '2026-12' as const, situacao: 'FECHADA' as const },
      ...JANEIRO,
    ];

    expect(paraCriar({ ...valido, iniciais }, faturas).valoresIniciais).toEqual([
      { mesReferencia: '2027-01', valor: '-1234.56' },
    ]);
    expect(paraCriar({ ...valido, iniciais: { '2027-01': '' } }, JANEIRO).valoresIniciais).toEqual(
      [],
    );
  });
});

describe('tipoDoOutro', () => {
  it('só muda o outro quando o jeito de contar é diferente', () => {
    expect(tipoDoOutro('DIA_UTIL', 'DIA_FIXO')).toBe('DIA_UTIL');
    expect(tipoDoOutro('DIA_UTIL', 'ULTIMO_DIA')).toBe('DIA_UTIL');
    expect(tipoDoOutro('ULTIMO_DIA', 'DIA_UTIL')).toBe('DIA_FIXO');
    expect(tipoDoOutro('ULTIMO_DIA', 'DIA_FIXO')).toBeNull();
    expect(tipoDoOutro('DIA_UTIL', 'DIA_UTIL')).toBeNull();
  });
});

describe('parametrosDasDatas', () => {
  it('último dia vai sem o número', () => {
    expect(
      parametrosDasDatas({ ...valido, tipoVencimento: 'ULTIMO_DIA', numeroVencimento: '' }),
    ).toEqual({
      fechamentoTipo: 'DIA_FIXO',
      fechamentoNumero: '10',
      vencimentoTipo: 'ULTIMO_DIA',
    });
  });

  it('incompleta, fora do limite ou no mesmo dia não busca', () => {
    expect(parametrosDasDatas({ ...valido, numeroFechamento: '' })).toBeNull();
    expect(parametrosDasDatas({ ...valido, numeroVencimento: '32' })).toBeNull();
    expect(parametrosDasDatas({ ...valido, numeroVencimento: '10' })).toBeNull();
  });
});
