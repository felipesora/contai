import { barrasDoMenorSaldo } from '@/features/painel/lib/menorSaldoPorMes';
import { aVista, opcaoFalsa } from '@/features/painel/test/possoComprarFalso';

describe('barrasDoMenorSaldo', () => {
  it('na escala do maior valor absoluto, com o menor saldo marcado', () => {
    const barras = barrasDoMenorSaldo(opcaoFalsa());
    expect(barras.map(({ dia, fracao, menor }) => ({ dia, fracao, menor }))).toEqual([
      { dia: 6, fracao: 0.5, menor: true },
      { dia: 5, fracao: 1, menor: false },
    ]);
  });

  it('o negativo também tem tamanho, mesmo se for o maior', () => {
    const [janeiro, fevereiro] = barrasDoMenorSaldo(
      aVista({
        meses: [
          { mes: '2027-01', menorSaldo: '-1000.00', data: '2027-01-06' },
          { mes: '2027-02', menorSaldo: '250.00', data: '2027-02-05' },
        ],
      }),
    );
    expect(janeiro).toMatchObject({ negativo: true, fracao: 1 });
    expect(fevereiro).toMatchObject({ negativo: false, fracao: 0.25 });
  });

  it('nenhum destaque quando o menor saldo cai depois dos meses do gráfico', () => {
    const barras = barrasDoMenorSaldo(opcaoFalsa({ dataDoMenorSaldo: '2027-10-06' }));
    expect(barras.some(({ menor }) => menor)).toBe(false);
  });

  it('tudo zero não divide por zero', () => {
    const meses = [{ mes: '2027-01' as const, menorSaldo: '0.00', data: '2027-01-06' }];
    expect(barrasDoMenorSaldo(opcaoFalsa({ meses }))[0].fracao).toBe(0);
  });
});
