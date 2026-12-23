import type { FaturaDaCompra } from '@/api/cartoes';
import {
  esquemaParcelada,
  faturaAtualDoCartao,
  oQueFalta,
  parcelaDaAtual,
  paraParcelada,
  PARCELADA_VAZIA,
  primeiraFatura,
} from '@/features/cartao/lib/esquemasParcelada';
import type { Mes } from '@/lib/mes';

const resumo = (mesReferencia: Mes) => ({
  mesReferencia,
  fechamento: '2026-12-11',
  vencimento: '2026-12-18',
  situacao: 'ABERTA' as const,
});
const destino = (sugerida: Mes, opcoes: Mes[]): FaturaDaCompra => ({
  sugerida: resumo(sugerida),
  opcoes: opcoes.map(resumo),
});
const form = (dados: Partial<typeof PARCELADA_VAZIA>) => ({ ...PARCELADA_VAZIA, ...dados });

/** A tabela da issue #276, a mesma que o backend confere. */
describe('oQueFalta', () => {
  it.each([
    ['600', '3', '0', false, { faltam: 3, primeira: '200.00', demais: '200.00', total: '600.00' }],
    ['600', '3', '0', true, { faltam: 2, primeira: '200.00', demais: '200.00', total: '400.00' }],
    ['1000', '10', '5', true, { faltam: 4, primeira: '100.00', demais: '100.00', total: '400.00' }],
    [
      '1000',
      '10',
      '5',
      false,
      { faltam: 5, primeira: '100.00', demais: '100.00', total: '500.00' },
    ],
    ['100', '3', '1', false, { faltam: 2, primeira: '33.33', demais: '33.33', total: '66.66' }],
    ['300', '3', '2', false, { faltam: 1, primeira: '100.00', demais: '100.00', total: '100.00' }],
    // A sobra dos centavos só entra com a 1ª parcela
    ['100', '3', '0', false, { faltam: 3, primeira: '33.34', demais: '33.33', total: '100.00' }],
    ['100', '3', '0', true, { faltam: 2, primeira: '33.33', demais: '33.33', total: '66.66' }],
  ])('%s em %s, %s pagas, incluída %s', (valorTotal, parcelas, pagas, incluida, esperado) => {
    expect(oQueFalta({ valorTotal, parcelas, pagas }, incluida)).toEqual(esperado);
  });

  it('nada a criar, e campo que falta', () => {
    expect(oQueFalta({ valorTotal: '300', parcelas: '3', pagas: '2' }, true)?.faltam).toBe(0);
    expect(oQueFalta({ valorTotal: '', parcelas: '3', pagas: '0' }, true)).toBeNull();
    expect(oQueFalta({ valorTotal: '300', parcelas: '1', pagas: '0' }, true)).toBeNull();
    expect(oQueFalta({ valorTotal: '300', parcelas: '3', pagas: '3' }, true)).toBeNull();
    expect(oQueFalta({ valorTotal: '0,02', parcelas: '3', pagas: '0' }, true)).toBeNull();
  });
});

describe('a fatura atual', () => {
  it('pergunta se ela recebe compras; senão, a parcela dela já foi', () => {
    expect(faturaAtualDoCartao(destino('2027-01', ['2027-01', '2027-02'])).pergunta).toBe('NO_APP');
    expect(faturaAtualDoCartao(destino('2027-01', ['2027-02']))).toEqual({
      mes: '2027-01',
      pergunta: null,
      incluidaSemPerguntar: true,
    });
  });

  it('a primeira fatura vira o ano', () => {
    expect(primeiraFatura('2026-12', true)).toBe('2027-01');
    expect(primeiraFatura('2026-12', false)).toBe('2026-12');
  });

  it('a parcela dela é a seguinte às pagas', () => {
    expect(parcelaDaAtual({ parcelas: '10', pagas: '5' })).toBe(6);
    expect(parcelaDaAtual({ parcelas: '', pagas: '5' })).toBeNull();
  });
});

describe('paraParcelada', () => {
  const dados = form({ valorTotal: '1.000,00', parcelas: '10', pagas: '5', incluida: 'SIM' });

  it('manda o que a pessoa respondeu', () => {
    const atual = { mes: '2027-01', pergunta: 'NO_APP', incluidaSemPerguntar: true } as const;
    expect(paraParcelada(dados, atual)).toEqual({
      descricao: null,
      valorTotal: '-1000.00',
      parcelas: 10,
      pagas: 5,
      faturaAtualIncluida: true,
      faturaAtual: '2027-01',
    });
  });

  it('sem pergunta na tela, ignora a resposta guardada', () => {
    const atual = { mes: '2027-01', pergunta: null, incluidaSemPerguntar: false } as const;
    expect(paraParcelada(dados, atual).faturaAtualIncluida).toBe(false);
  });
});

describe('esquemaParcelada', () => {
  const erros = (dados: Partial<typeof PARCELADA_VAZIA>) => {
    const lido = esquemaParcelada.safeParse({
      ...form({ valorTotal: '100', parcelas: '3', ...dados }),
      categoriaId: '',
    });
    return lido.success
      ? {}
      : Object.fromEntries(lido.error.issues.map((i) => [i.path.join('.'), i.message]));
  };

  it('de 2 a 48 vezes', () => {
    expect(erros({ parcelas: '2' })).toEqual({});
    expect(erros({ parcelas: '48' })).toEqual({});
    for (const parcelas of ['', '0', '1', '49', '3,5']) {
      expect(erros({ parcelas })).toEqual({ parcelas: 'Informe de 2 a 48 vezes.' });
    }
  });

  it('pagas de 0 até uma antes da última', () => {
    expect(erros({ pagas: '2' })).toEqual({});
    for (const pagas of ['', '3', '-1']) {
      expect(erros({ pagas })).toEqual({ pagas: 'Informe de 0 a 2.' });
    }
  });

  it('valor', () => {
    expect(erros({ valorTotal: '' })).toMatchObject({ valorTotal: expect.any(String) });
    expect(erros({ valorTotal: '0,00' })).toEqual({
      valorTotal: 'O valor precisa ser maior que zero.',
    });
    expect(erros({ valorTotal: '0,02' })).toEqual({
      valorTotal: 'Cada parcela deve ter pelo menos R$ 0,01.',
    });
  });
});
