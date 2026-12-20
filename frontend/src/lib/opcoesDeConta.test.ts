import type { Conta } from '@/api/contas';
import { opcoesDeConta } from './opcoesDeConta';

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
