import { textoDoDestino } from './destinoDaCompra';

const janeiro = {
  mesReferencia: '2027-01',
  fechamento: '2027-01-11',
  vencimento: '2027-01-18',
} as const;

describe('textoDoDestino', () => {
  it('diz quando a fatura fecha e quando vence, para explicar em qual a compra cai', () => {
    expect(textoDoDestino({ ...janeiro, situacao: 'ABERTA' })).toBe(
      'Vai para a fatura de janeiro de 2027, que fecha em 11/01/2027 e vence em 18/01/2027.',
    );
    expect(textoDoDestino({ ...janeiro, situacao: 'FUTURA' }, 3)).toBe(
      'A primeira parcela vai para a fatura de janeiro de 2027, que fecha em 11/01/2027 e vence em 18/01/2027.',
    );
  });

  it('na fatura que já fechou, fala no passado', () => {
    expect(textoDoDestino({ ...janeiro, situacao: 'FECHADA' })).toBe(
      'Vai para a fatura de janeiro de 2027, que fechou em 11/01/2027 e vence em 18/01/2027.',
    );
  });
});
