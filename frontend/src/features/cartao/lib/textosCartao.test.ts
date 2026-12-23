import { descreverRegra, previaDaFatura, regraNoCartao } from './textosCartao';

describe('descreverRegra', () => {
  it('escreve o modo junto do número', () => {
    expect(descreverRegra({ tipo: 'DIA_FIXO', numero: '10' })).toBe('dia 10');
    expect(descreverRegra({ tipo: 'DIA_UTIL', numero: ' 4 ' })).toBe('4º dia útil');
    expect(descreverRegra({ tipo: 'ULTIMO_DIA', numero: '' })).toBe('último dia do mês');
  });
});

describe('regraNoCartao', () => {
  it('escreve a regra em poucas palavras, e um traço enquanto falta o número', () => {
    expect(regraNoCartao('DIA_FIXO', 10)).toBe('dia 10');
    expect(regraNoCartao('DIA_UTIL', '4')).toBe('4º dia útil');
    expect(regraNoCartao('ULTIMO_DIA', null)).toBe('último dia');
    expect(regraNoCartao('DIA_FIXO', '')).toBe('––');
  });
});

describe('previaDaFatura', () => {
  it('diz as datas e o modo de cada uma, para um modo errado ficar óbvio', () => {
    const janeiro = {
      mesReferencia: '2027-01',
      fechamento: '2027-01-07',
      vencimento: '2027-01-15',
    } as const;
    expect(
      previaDaFatura(
        janeiro,
        { tipo: 'DIA_UTIL', numero: '4' },
        { tipo: 'DIA_UTIL', numero: '10' },
      ),
    ).toBe(
      'Na fatura de janeiro de 2027: fecha em 07/01/2027 (4º dia útil) e vence em 15/01/2027 (10º dia útil).',
    );
  });
});
