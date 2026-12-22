import { avisoDeLimite, avisoDeSaldo, type Saida } from './avisoDeSaldo';
import { ocultarValores } from './valoresOcultos';

afterEach(() => ocultarValores(false));

const conta = { nome: 'Inter', saldoAtual: '1500.00', dataReferencia: '2026-12-15' };
const saida = (dados: Partial<Saida> = {}): Saida => ({
  valor: '2000.00',
  data: '2026-12-20',
  jaEstavaNoSaldo: false,
  ...dados,
});
/** O Intl separa "R$" do número com espaço inseparável. */
const texto = (aviso: string | null) => aviso?.replace(/\s/g, ' ');

describe('avisoDeSaldo ao criar', () => {
  it('diz quanto a conta tem e com quanto fica', () => {
    expect(texto(avisoDeSaldo(conta, saida()))).toBe(
      'A conta Inter tem R$ 1.500,00. Depois disso, ela fica com -R$ 500,00.',
    );
  });

  it('usar o saldo inteiro não avisa; um centavo a mais avisa', () => {
    expect(avisoDeSaldo(conta, saida({ valor: '1500.00' }))).toBeNull();
    expect(texto(avisoDeSaldo(conta, saida({ valor: '1500.01' })))).toContain('-R$ 0,01');
  });

  it('avisa também em conta que já está negativa', () => {
    const negativa = { ...conta, saldoAtual: '-100.00' };
    expect(texto(avisoDeSaldo(negativa, saida({ valor: '50.00' })))).toContain('-R$ 150,00');
  });

  it.each([
    ['valor ainda não digitado', { valor: null }],
    ['sem data', { data: '' }],
    ['data anterior à referência', { data: '2026-12-14' }],
    ['no dia da referência, já estava no saldo', { data: '2026-12-15', jaEstavaNoSaldo: true }],
  ])('não avisa: %s', (_, dados) => {
    expect(avisoDeSaldo(conta, saida(dados))).toBeNull();
  });

  it('no dia da referência, avisa se não estava no saldo', () => {
    expect(avisoDeSaldo(conta, saida({ data: '2026-12-15' }))).not.toBeNull();
  });

  it('depois da referência, a resposta antiga não vale', () => {
    expect(avisoDeSaldo(conta, saida({ jaEstavaNoSaldo: true }))).not.toBeNull();
  });
});

describe('avisoDeSaldo ao editar', () => {
  // O saldo de 1.500,00 já conta esta saída
  const gravada = saida({ valor: '1000.00' });

  it('desconta o valor antigo antes de comparar', () => {
    expect(avisoDeSaldo(conta, saida({ valor: '2500.00' }), gravada)).toBeNull();
    expect(texto(avisoDeSaldo(conta, saida({ valor: '2600.00' }), gravada))).toBe(
      'Com essa mudança, a conta Inter fica com -R$ 100,00.',
    );
  });

  it('conta já negativa: só avisa se a mudança piorar', () => {
    const negativa = { ...conta, saldoAtual: '-100.00' };
    expect(avisoDeSaldo(negativa, gravada, gravada)).toBeNull();
    expect(avisoDeSaldo(negativa, saida({ valor: '950.00' }), gravada)).toBeNull();
    expect(avisoDeSaldo(negativa, saida({ valor: '1010.00' }), gravada)).not.toBeNull();
  });

  it('a que não mexia no saldo e passa a mexer conta inteira', () => {
    const antiga = saida({ data: '2026-12-01' });
    expect(texto(avisoDeSaldo(conta, saida(), antiga))).toContain('-R$ 500,00');
  });
});

describe('avisoDeLimite', () => {
  it('diz em quanto passa', () => {
    expect(texto(avisoDeLimite('600.00', '1000.00'))).toBe(
      'Essa compra passa do limite disponível em R$ 400,00.',
    );
    expect(avisoDeLimite('600.00', '600.00')).toBeNull();
  });

  it('não avisa em cartão sem limite nem antes do valor', () => {
    expect(avisoDeLimite(null, '1000.00')).toBeNull();
    expect(avisoDeLimite('600.00', null)).toBeNull();
  });

  it('na edição, desconta o valor antigo e só avisa se piorar', () => {
    expect(avisoDeLimite('600.00', '1000.00', '400.00')).toBeNull();
    expect(texto(avisoDeLimite('600.00', '1050.00', '400.00'))).toBe(
      'Com essa mudança, a compra passa do limite disponível em R$ 50,00.',
    );
    expect(avisoDeLimite('-50.00', '400.00', '400.00')).toBeNull();
  });
});

it('com os valores ocultos, avisa sem nenhum número', () => {
  ocultarValores(true);
  expect(avisoDeSaldo(conta, saida())).toBe('Esse valor passa do saldo da conta Inter.');
  expect(avisoDeSaldo(conta, saida({ valor: '2600.00' }), saida({ valor: '1000.00' }))).toBe(
    'Esse valor passa do saldo da conta Inter.',
  );
  expect(avisoDeLimite('600.00', '1000.00')).toBe('Essa compra passa do limite disponível.');
});
