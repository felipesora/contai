import { hojeIso } from '@/lib/datas';
import { formatarMoeda } from '@/lib/formatadores';
import {
  efeitoNoSaldo,
  esquemaMovimento,
  perguntaAnterior,
  rotuloDaData,
} from './movimentoNaConta';

describe('esquemaMovimento', () => {
  const valido = {
    valor: '4.000,00',
    data: '2026-12-01',
    contaId: 'c-1',
    jaEstavaAntes: '',
    jaEstavaNoSaldo: 'nao',
  };
  const erros = (dados: object, referencia?: string) =>
    esquemaMovimento(referencia)
      .safeParse(dados)
      .error?.issues.map((i) => [i.path.join('.'), i.message]);

  it('aceita o previsto preenchido', () => {
    expect(esquemaMovimento().safeParse(valido).success).toBe(true);
    expect(esquemaMovimento('2026-12-01').safeParse(valido).success).toBe(true);
  });

  it('pede a conta e recusa data futura', () => {
    expect(esquemaMovimento().safeParse({ ...valido, contaId: '' }).success).toBe(false);
    expect(esquemaMovimento().safeParse({ ...valido, data: '2999-01-01' }).success).toBe(false);
    expect(esquemaMovimento().safeParse({ ...valido, data: hojeIso() }).success).toBe(true);
  });

  it('data anterior à referência pede a resposta', () => {
    expect(erros(valido, '2026-12-19')).toEqual([
      ['jaEstavaAntes', 'Responda se esse valor já estava no saldo.'],
    ]);
    expect(erros({ ...valido, jaEstavaAntes: 'sim' }, '2026-12-19')).toBeUndefined();
  });

  it('com "Não", recusa data anterior à referência', () => {
    expect(erros({ ...valido, jaEstavaAntes: 'nao' }, '2026-12-19')).toEqual([
      ['data', 'Se não estava no saldo, a data precisa ser de 19/12/2026 em diante.'],
    ]);
    const naReferencia = { ...valido, jaEstavaAntes: 'nao', data: '2026-12-19' };
    expect(erros(naReferencia, '2026-12-19')).toBeUndefined();
  });

  it('recusa data antes da mínima', () => {
    const minimo = { data: '2026-12-10', mensagem: 'Antes do fechamento.' };
    const resultado = esquemaMovimento(undefined, minimo).safeParse(valido);
    expect(resultado.error?.issues.map((i) => i.message)).toEqual(['Antes do fechamento.']);
    expect(
      esquemaMovimento(undefined, minimo).safeParse({ ...valido, data: '2026-12-10' }).success,
    ).toBe(true);
  });
});

describe('textos do saldo', () => {
  it('a pergunta de data anterior traz o saldo e a data informados, com o texto do tipo', () => {
    const conta = { saldoInformado: '1000.00', dataReferencia: '2026-12-19' };
    const saldo = `${formatarMoeda('1000.00')} que você informou em 19/12/2026`;
    expect(perguntaAnterior('RECEITA', conta)).toBe(
      `Esse dinheiro já estava no saldo de ${saldo}?`,
    );
    expect(perguntaAnterior('DESPESA', conta)).toBe(
      `Esse pagamento já tinha saído do saldo de ${saldo}?`,
    );
  });

  it('com "Não", o rótulo da data pergunta quando o dinheiro mudou', () => {
    expect(rotuloDaData('RECEITA', '')).toBe('Data');
    expect(rotuloDaData('RECEITA', 'sim')).toBe('Data');
    expect(rotuloDaData('RECEITA', 'nao')).toBe('Em que dia caiu?');
    expect(rotuloDaData('DESPESA', 'nao')).toBe('Em que dia você pagou?');
  });

  it('o efeito no saldo usa o valor digitado', () => {
    expect(efeitoNoSaldo('sim', '5.000,00')).toBe(
      'O saldo da conta não muda. O lançamento entra só no histórico.',
    );
    expect(efeitoNoSaldo('nao', '5.000,00')).toBe(
      `O saldo da conta muda em ${formatarMoeda('5000.00')}.`,
    );
    expect(efeitoNoSaldo('nao', 'abc')).toBe('O saldo da conta muda.');
  });
});
