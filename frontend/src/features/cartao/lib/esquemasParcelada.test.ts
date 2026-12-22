import type { FaturaDaCompra } from '@/api/cartoes';
import {
  esquemaParcelada,
  inicioDasParcelas,
  paraCompra,
  parceladaDigitada,
  PARCELADA_VAZIA,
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

describe('inicioDasParcelas', () => {
  const normal = destino('2027-01', ['2026-12', '2027-01', '2027-02']);

  it('começa na próxima se a atual já foi contada, e na atual se não foi', () => {
    expect(inicioDasParcelas(normal, 'SIM')).toMatchObject({ primeira: '2027-02', recebe: true });
    expect(inicioDasParcelas(normal, 'NAO')).toMatchObject({ primeira: '2027-01', recebe: true });
  });

  it('vira o ano', () => {
    const dezembro = destino('2026-12', ['2026-12', '2027-01']);
    expect(inicioDasParcelas(dezembro, 'SIM').primeira).toBe('2027-01');
  });

  it('se a atual não recebe compras, começa na próxima seja qual for a resposta', () => {
    const semAtual = destino('2027-01', ['2027-02']);
    for (const resposta of ['SIM', 'NAO'] as const) {
      expect(inicioDasParcelas(semAtual, resposta)).toMatchObject({
        pergunta: false,
        primeira: '2027-02',
        recebe: true,
      });
    }
  });

  it('avisa quando a fatura em que começaria não recebe compras', () => {
    expect(inicioDasParcelas(destino('2027-01', ['2027-01']), 'SIM').recebe).toBe(false);
    expect(inicioDasParcelas(destino('2027-01', ['2027-01']), 'NAO').recebe).toBe(true);
    expect(inicioDasParcelas(destino('2027-01', []), 'NAO').recebe).toBe(false);
  });
});

describe('paraCompra', () => {
  it('multiplica em centavos, sem erro de ponto flutuante', () => {
    const compra = paraCompra(form({ valor: '33,33', faltam: '3' }), '2027-02', '2026-12-22');
    expect(compra).toEqual({
      tipo: 'COMPRA',
      valor: '-99.99',
      parcelas: 3,
      data: '2026-12-22',
      descricao: null,
      categoriaId: null,
      mesFatura: '2027-02',
    });
  });

  it('falta um campo: ainda não há conta', () => {
    expect(parceladaDigitada({ valor: '', faltam: '3' })).toBeNull();
    expect(parceladaDigitada({ valor: '0', faltam: '3' })).toBeNull();
    expect(parceladaDigitada({ valor: '10', faltam: '49' })).toBeNull();
  });
});

describe('esquemaParcelada', () => {
  const vale = (dados: Partial<typeof PARCELADA_VAZIA>) =>
    esquemaParcelada.safeParse(form({ valor: '10', faltam: '1', ...dados })).success;

  it('aceita de 1 a 48 parcelas', () => {
    expect(vale({ faltam: '1' })).toBe(true);
    expect(vale({ faltam: '48' })).toBe(true);
    expect(vale({ faltam: '49' })).toBe(false);
    expect(vale({ faltam: '0' })).toBe(false);
  });

  it('recusa valor zero ou vazio', () => {
    expect(vale({ valor: '0,00' })).toBe(false);
    expect(vale({ valor: '' })).toBe(false);
  });
});
