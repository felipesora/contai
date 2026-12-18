import { perguntaMesmoDia, posicaoNaReferencia } from './referenciaDaConta';

describe('posicaoNaReferencia', () => {
  it('compara a data do lançamento com a data de referência', () => {
    expect(posicaoNaReferencia('2026-12-05', '2026-12-15')).toBe('antes');
    expect(posicaoNaReferencia('2026-12-15', '2026-12-15')).toBe('mesmoDia');
    expect(posicaoNaReferencia('2027-01-02', '2026-12-15')).toBe('depois');
  });
});

describe('perguntaMesmoDia', () => {
  it('diz o dia em que o saldo foi informado, e não "hoje"', () => {
    expect(perguntaMesmoDia('2026-12-05')).toBe(
      'Esse valor já estava no saldo que você informou em 05/12/2026?',
    );
  });
});
