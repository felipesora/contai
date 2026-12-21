import { descreverRegra, explicarRegra, previaDaFatura } from './textosCartao';

describe('descreverRegra', () => {
  it('escreve o modo junto do número', () => {
    expect(descreverRegra({ tipo: 'DIA_FIXO', numero: '10' })).toBe('dia 10');
    expect(descreverRegra({ tipo: 'DIA_UTIL', numero: ' 4 ' })).toBe('4º dia útil');
    expect(descreverRegra({ tipo: 'ULTIMO_DIA', numero: '' })).toBe('último dia do mês');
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

describe('explicarRegra', () => {
  it('uma frase curta por modo, sem repetir o ajuste de fim de semana', () => {
    expect(explicarRegra('DIA_UTIL')).toBe('Conta só os dias úteis do mês.');
    expect(explicarRegra('DIA_FIXO')).toBe('O mesmo dia todo mês.');
    expect(explicarRegra('ULTIMO_DIA')).toBe('O último dia de cada mês.');
  });
});
