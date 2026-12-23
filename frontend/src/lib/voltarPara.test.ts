import { destinoDeVolta, estadoDeVolta } from './voltarPara';

const padrao = '/contas/c-1';

describe('destinoDeVolta', () => {
  it('sem estado ou com origem desconhecida, volta para o padrão', () => {
    expect(destinoDeVolta(undefined, padrao)).toBe(padrao);
    expect(destinoDeVolta(null, padrao)).toBe(padrao);
    expect(destinoDeVolta({ voltarPara: 'https://site.com' }, padrao)).toBe(padrao);
    expect(destinoDeVolta({ voltarPara: 'toString' }, padrao)).toBe(padrao);
  });

  it('volta para Lançamentos com os filtros', () => {
    expect(destinoDeVolta(estadoDeVolta('lancamentos'), padrao)).toBe('/lancamentos');
    expect(
      destinoDeVolta(
        estadoDeVolta('lancamentos', 'tipo=DESPESA&categoria=sem&busca=feira'),
        padrao,
      ),
    ).toBe('/lancamentos?tipo=DESPESA&categoria=sem&busca=feira');
  });

  it('origem de um cartão usa o cartão da tela, e só o mês da fatura', () => {
    const daFatura = estadoDeVolta('fatura', 'fatura=2027-03&outro=1');
    expect(destinoDeVolta(daFatura, padrao, 'k-1')).toBe('/cartoes/k-1?fatura=2027-03');
    expect(destinoDeVolta(estadoDeVolta('parceladas'), padrao, 'k-1')).toBe(
      '/cartoes/k-1/parceladas',
    );
    expect(destinoDeVolta(estadoDeVolta('cartoes'), padrao, 'k-1')).toBe('/cartoes');
    expect(destinoDeVolta(daFatura, padrao)).toBe(padrao);
    expect(destinoDeVolta({ ...daFatura, cartaoId: 'k-9' }, padrao)).toBe(padrao);
  });

  it('descarta parâmetro desconhecido e nunca sai de /lancamentos', () => {
    expect(destinoDeVolta(estadoDeVolta('lancamentos', 'outro=1&conta=c-1'), padrao)).toBe(
      '/lancamentos?conta=c-1',
    );
    expect(destinoDeVolta({ voltarPara: 'lancamentos', parametros: '//site.com' }, padrao)).toBe(
      '/lancamentos',
    );
    expect(destinoDeVolta({ voltarPara: 'lancamentos', parametros: 'busca=/../x#y' }, padrao)).toBe(
      '/lancamentos?busca=%2F..%2Fx%23y',
    );
    expect(destinoDeVolta({ voltarPara: 'lancamentos', parametros: 42 }, padrao)).toBe(
      '/lancamentos',
    );
  });
});
