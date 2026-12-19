import type { Conta } from '@/api/contas';
import {
  OPCOES_MES_DO_ANO,
  opcoesDeConta,
  opcoesDeInicio,
  opcoesDeUltimoMes,
  ultimoMesSugerido,
} from './opcoes';

const conta = (id: string, nome: string) => ({ id, nome }) as Conta;

describe('opcoesDeConta', () => {
  it('na criação, com uma conta só, ela é a única opção', () => {
    expect(opcoesDeConta([conta('c-1', 'Nubank')], null)).toEqual([
      { valor: 'c-1', rotulo: 'Nubank' },
    ]);
  });

  it('na criação, com mais de uma, pede a escolha', () => {
    expect(opcoesDeConta([conta('c-1', 'Nubank'), conta('c-2', 'Itaú')], null)).toEqual([
      { valor: '', rotulo: 'Escolha a conta' },
      { valor: 'c-1', rotulo: 'Nubank' },
      { valor: 'c-2', rotulo: 'Itaú' },
    ]);
  });

  it('na edição, a atual arquivada entra nas opções', () => {
    expect(
      opcoesDeConta([conta('c-1', 'Nubank')], { id: 'c-9', nome: 'Antiga', arquivada: true }),
    ).toEqual([
      { valor: 'c-9', rotulo: 'Antiga (arquivada)' },
      { valor: 'c-1', rotulo: 'Nubank' },
    ]);
  });

  it('na edição, a atual ativa não se repete', () => {
    expect(
      opcoesDeConta([conta('c-1', 'Nubank'), conta('c-2', 'Itaú')], {
        id: 'c-2',
        nome: 'Itaú',
        arquivada: false,
      }),
    ).toEqual([
      { valor: 'c-1', rotulo: 'Nubank' },
      { valor: 'c-2', rotulo: 'Itaú' },
    ]);
  });
});

describe('opções de mês', () => {
  it('mês do ano vai de Janeiro (1) a Dezembro (12)', () => {
    expect(OPCOES_MES_DO_ANO).toHaveLength(12);
    expect(OPCOES_MES_DO_ANO[0]).toEqual({ valor: '1', rotulo: 'Janeiro' });
    expect(OPCOES_MES_DO_ANO[11]).toEqual({ valor: '12', rotulo: 'Dezembro' });
  });

  it('início: do mês atual até 24 meses depois', () => {
    const opcoes = opcoesDeInicio('2026-12');
    expect(opcoes).toHaveLength(25);
    expect(opcoes[0]).toEqual({ valor: '2026-12', rotulo: 'Dezembro de 2026' });
    expect(opcoes.at(-1)?.valor).toBe('2028-12');
  });

  it('último mês: do início, mesmo passado, até 24 meses depois do atual', () => {
    const opcoes = opcoesDeUltimoMes('2026-10', '2026-12');
    expect(opcoes[0].valor).toBe('2026-10');
    expect(opcoes.at(-1)?.valor).toBe('2028-12');
  });

  it('último mês de uma recorrência que ainda não começou: conta a partir do início', () => {
    const opcoes = opcoesDeUltimoMes('2027-03', '2026-12');
    expect(opcoes[0].valor).toBe('2027-03');
    expect(opcoes.at(-1)?.valor).toBe('2029-03');
  });

  it('o último mês sugerido é o atual, ou o início se ele for depois', () => {
    expect(ultimoMesSugerido('2026-10', '2026-12')).toBe('2026-12');
    expect(ultimoMesSugerido('2027-03', '2026-12')).toBe('2027-03');
  });
});
