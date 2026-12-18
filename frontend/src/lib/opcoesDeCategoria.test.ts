import type { Categoria } from '@/api/categorias';
import { opcoesDeCategoriaDoLancamento } from './opcoesDeCategoria';

describe('opcoesDeCategoriaDoLancamento', () => {
  const ativas: Categoria[] = [
    { id: 'cat-m', nome: 'Mercado', tipo: 'DESPESA', arquivada: false },
    { id: 'cat-t', nome: 'Trabalho', tipo: 'RECEITA', arquivada: false },
  ];

  it('"Sem categoria" e as ativas do mesmo tipo', () => {
    expect(opcoesDeCategoriaDoLancamento('DESPESA', ativas, null)).toEqual([
      { valor: '', rotulo: 'Sem categoria' },
      { valor: 'cat-m', rotulo: 'Mercado' },
    ]);
  });

  it('a atual fora das ativas é arquivada; sem a lista, aparece só com o nome', () => {
    const bicos = { id: 'cat-b', nome: 'Bicos' };
    expect(opcoesDeCategoriaDoLancamento('RECEITA', ativas, bicos)).toEqual([
      { valor: '', rotulo: 'Sem categoria' },
      { valor: 'cat-b', rotulo: 'Bicos (arquivada)' },
      { valor: 'cat-t', rotulo: 'Trabalho' },
    ]);
    expect(opcoesDeCategoriaDoLancamento('RECEITA', undefined, bicos)).toEqual([
      { valor: '', rotulo: 'Sem categoria' },
      { valor: 'cat-b', rotulo: 'Bicos' },
    ]);
  });
});
