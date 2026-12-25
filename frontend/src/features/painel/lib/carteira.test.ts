import type { Vencimento } from '@/features/painel/api/painel';
import { saldosFalsos, vencimentoFalso } from '@/features/painel/test/backendPainel';
import { ocultarValores } from '@/lib/valoresOcultos';
import { conteudoDaCarteira, type DadosDaCarteira } from './carteira';

afterEach(() => ocultarValores(false));

// Sexta-feira, dia ímpar
const HOJE = '2026-12-25';
const DIA_PAR = '2026-12-24';

function conta(nome: string, data: string, valor: string, dados: Partial<Vencimento> = {}) {
  return vencimentoFalso({
    nome,
    data,
    valor,
    recorrenciaId: `r-${nome}`,
    mesReferencia: data.slice(0, 7) as Vencimento['mesReferencia'],
    ...dados,
  });
}

const cartao = { id: 'k-1', nome: 'Nubank' };
const luz = conta('Conta de luz', '2026-12-18', '-164.20', { atrasado: true });
const agua = conta('Água', '2026-12-21', '-88.40', { atrasado: true });
const academia = conta('Academia', '2026-12-28', '-119.90');
const fatura = conta('Fatura Nubank', '2026-12-28', '-397.20', {
  tipo: 'FATURA',
  cartao,
  recorrenciaId: null,
  acao: 'PAGAR',
});
const faturaAberta = { ...fatura, acao: null };
const condominio = conta('Condomínio', '2026-12-31', '-420.00');
const aluguel = conta('Aluguel', '2027-01-11', '-1650.00');

const previsto = (saldo: string) => ({ ...saldosFalsos('2026-12').previsto!, saldo });

function carteira(dados: Partial<DadosDaCarteira> = {}) {
  const conteudo = conteudoDaCarteira({
    vencimentos: [],
    previsto: previsto('800.00'),
    hoje: HOJE,
    nome: 'Marina Souza Lima',
    primeiraVez: false,
    recemPago: null,
    valoresOcultos: false,
    ...dados,
  });
  // O Intl separa "R$" do número com espaço inseparável
  return { ...conteudo, texto: conteudo.texto.replace(/\s/g, ' ') };
}

describe('textos', () => {
  it.each([
    [
      'várias',
      [condominio, academia],
      'Conta de luz: pagamento confirmado. Faltam 2 contas em dezembro.',
    ],
    ['uma', [condominio], 'Conta de luz: pagamento confirmado. Falta 1 conta em dezembro.'],
    [
      'nenhuma',
      [aluguel],
      'Conta de luz: pagamento confirmado. Nenhuma conta a pagar até o fim de dezembro.',
    ],
  ])('PAGA, com o que resta no mês: %s', (_, vencimentos, texto) => {
    expect(carteira({ recemPago: luz, vencimentos })).toEqual({
      situacao: 'PAGA',
      aparencia: 'paga',
      texto,
      vencimentoDoBotao: null,
    });
  });

  it('ATRASADA, uma', () => {
    expect(carteira({ vencimentos: [luz, academia] })).toEqual({
      situacao: 'ATRASADA',
      aparencia: 'conta',
      texto: 'Conta de luz venceu em 18/12, R$ 164,20. Já foi paga?',
      vencimentoDoBotao: luz,
    });
  });

  it('ATRASADA, várias', () => {
    expect(carteira({ vencimentos: [luz, agua, academia] })).toEqual({
      situacao: 'ATRASADA',
      aparencia: 'conta',
      texto: '2 contas atrasadas: R$ 252,60 no total.',
      vencimentoDoBotao: null,
    });
  });

  it('VENCENDO, uma', () => {
    expect(carteira({ vencimentos: [academia, condominio] })).toEqual({
      situacao: 'VENCENDO',
      aparencia: 'conta',
      texto: 'Academia vence segunda-feira, R$ 119,90. Já foi paga?',
      vencimentoDoBotao: academia,
    });
  });

  it('VENCENDO, a fatura fechada tem botão; a que não fechou, não', () => {
    expect(carteira({ vencimentos: [fatura] })).toMatchObject({
      texto: 'Fatura Nubank vence segunda-feira, R$ 397,20. Já foi paga?',
      vencimentoDoBotao: fatura,
    });
    expect(carteira({ vencimentos: [faturaAberta] })).toMatchObject({
      situacao: 'VENCENDO',
      texto: 'Fatura Nubank vence segunda-feira, R$ 397,20.',
      vencimentoDoBotao: null,
    });
  });

  it('VENCENDO, várias, até o dia da última', () => {
    expect(carteira({ vencimentos: [academia, fatura, condominio] })).toEqual({
      situacao: 'VENCENDO',
      aparencia: 'conta',
      texto: '2 contas vencem até segunda-feira: R$ 517,10 no total.',
      vencimentoDoBotao: null,
    });
  });

  it.each([
    ['2026-12-25', 'hoje', 'vencem hoje'],
    ['2026-12-26', 'amanhã', 'vencem até amanhã'],
    ['2026-12-27', 'domingo', 'vencem até domingo'],
  ])('VENCENDO em %s: "%s"', (data, dia, varias) => {
    const uma = { ...academia, data };
    expect(carteira({ vencimentos: [uma] }).texto).toBe(
      `Academia vence ${dia}, R$ 119,90. Já foi paga?`,
    );
    expect(carteira({ vencimentos: [uma, { ...fatura, data }] }).texto).toBe(
      `2 contas ${varias}: R$ 517,10 no total.`,
    );
  });

  it.each([
    [DIA_PAR, 'Com o que está previsto, vão faltar R$ 212,00 até 31/12.'],
    [HOJE, 'O saldo não cobre dezembro: faltam R$ 212,00.'],
  ])('FALTANDO em %s', (hoje, texto) => {
    expect(carteira({ hoje, previsto: previsto('-212.00') })).toEqual({
      situacao: 'FALTANDO',
      aparencia: 'vazia',
      texto,
      vencimentoDoBotao: null,
    });
  });

  it.each([
    [
      'várias contas no mês',
      [condominio, { ...condominio, recorrenciaId: 'r-2' }, aluguel],
      'Olá, Marina. Faltam 2 contas para fechar dezembro.',
    ],
    ['uma', [condominio, aluguel], 'Olá, Marina. Falta 1 conta para fechar dezembro.'],
    ['nenhuma', [aluguel], 'Olá, Marina. Nenhuma conta para pagar em dezembro.'],
  ])('BOAS_VINDAS, só com o primeiro nome: %s', (_, vencimentos, texto) => {
    expect(carteira({ primeiraVez: true, vencimentos })).toEqual({
      situacao: 'BOAS_VINDAS',
      aparencia: 'cheia',
      texto,
      vencimentoDoBotao: null,
    });
  });

  it.each([
    ['dia par', DIA_PAR, [condominio, aluguel], 'Próxima conta em 31/12. Nada vence até lá.'],
    ['dia ímpar', HOJE, [condominio, aluguel], 'Contas em dia. A próxima vence em 31/12.'],
    ['sem próxima', HOJE, [], 'Nenhuma conta para pagar nos próximos 30 dias.'],
  ])('EM_DIA, %s', (_, hoje, vencimentos, texto) => {
    expect(carteira({ hoje, vencimentos })).toEqual({
      situacao: 'EM_DIA',
      aparencia: 'cheia',
      texto,
      vencimentoDoBotao: null,
    });
  });
});

describe('qual situação vale', () => {
  it('a mais urgente; sem ela, a seguinte', () => {
    const tudo = {
      recemPago: condominio,
      vencimentos: [luz, academia],
      previsto: previsto('-212.00'),
      primeiraVez: true,
    };
    const semPago = { ...tudo, recemPago: null };
    const semAtrasada = { ...semPago, vencimentos: [academia] };
    const semVencendo = { ...semAtrasada, vencimentos: [] };
    const semFalta = { ...semVencendo, previsto: previsto('800.00') };
    const nada = { ...semFalta, primeiraVez: false };

    expect(
      [tudo, semPago, semAtrasada, semVencendo, semFalta, nada].map((d) => carteira(d).situacao),
    ).toEqual(['PAGA', 'ATRASADA', 'VENCENDO', 'FALTANDO', 'BOAS_VINDAS', 'EM_DIA']);
  });

  it('vence em 3 dias avisa; em 4, não', () => {
    expect(carteira({ vencimentos: [academia] }).situacao).toBe('VENCENDO');
    expect(carteira({ vencimentos: [{ ...academia, data: '2026-12-29' }] }).situacao).toBe(
      'EM_DIA',
    );
  });

  it.each([
    ['receita', { movimento: 'RECEITA' as const, valor: '900.00' }],
    ['recorrência no cartão', { conta: null, cartao }],
  ])('%s não conta, nem atrasada', (_, dados) => {
    const vencimentos = [
      { ...luz, ...dados },
      { ...academia, ...dados },
    ];
    expect(carteira({ vencimentos })).toMatchObject({
      situacao: 'EM_DIA',
      texto: 'Nenhuma conta para pagar nos próximos 30 dias.',
    });
    expect(carteira({ vencimentos, primeiraVez: true }).texto).toContain('Nenhuma conta');
    expect(carteira({ vencimentos, recemPago: condominio }).texto).toContain('Nenhuma conta');
  });

  it.each([
    ['zero', previsto('0.00'), 'EM_DIA'],
    ['-0,01', previsto('-0.01'), 'FALTANDO'],
    ['nulo', null, 'EM_DIA'],
  ])('saldo previsto %s', (_, saldo, situacao) => {
    expect(carteira({ previsto: saldo }).situacao).toBe(situacao);
  });
});

describe('valores ocultos', () => {
  const ocultos = { valoresOcultos: true, previsto: previsto('-212.00') };
  beforeEach(() => ocultarValores(true));

  it('nunca diz que vai faltar: passa para a situação seguinte', () => {
    expect(carteira(ocultos).situacao).toBe('EM_DIA');
    expect(carteira({ ...ocultos, primeiraVez: true }).situacao).toBe('BOAS_VINDAS');
  });

  it.each([
    ['uma atrasada', [luz], 'Conta de luz venceu em 18/12, R$ ••••. Já foi paga?'],
    ['várias atrasadas', [luz, agua], '2 contas atrasadas: R$ •••• no total.'],
    ['uma vencendo', [academia], 'Academia vence segunda-feira, R$ ••••. Já foi paga?'],
    ['várias vencendo', [academia, fatura], '2 contas vencem até segunda-feira: R$ •••• no total.'],
  ])('esconde o dinheiro: %s', (_, vencimentos, texto) => {
    expect(carteira({ ...ocultos, vencimentos }).texto).toBe(texto);
  });
});

describe('contas no mês', () => {
  it('na virada, a de janeiro vence logo, mas não é de dezembro', () => {
    const hoje = '2026-12-30';
    const deJaneiro = conta('Internet', '2027-01-02', '-99.90');
    expect(carteira({ hoje, vencimentos: [deJaneiro] }).situacao).toBe('VENCENDO');
    expect(carteira({ hoje, vencimentos: [deJaneiro], recemPago: luz }).texto).toBe(
      'Conta de luz: pagamento confirmado. Nenhuma conta a pagar até o fim de dezembro.',
    );
  });

  it('as atrasadas contam, mesmo as de meses anteriores', () => {
    const deNovembro = conta('Gás', '2026-11-20', '-60.00', { atrasado: true });
    expect(carteira({ vencimentos: [deNovembro], recemPago: luz }).texto).toContain(
      'Falta 1 conta em dezembro.',
    );
  });

  it('não conta a recém-paga que ainda está na lista', () => {
    expect(carteira({ vencimentos: [luz, condominio], recemPago: luz }).texto).toBe(
      'Conta de luz: pagamento confirmado. Falta 1 conta em dezembro.',
    );
  });
});
