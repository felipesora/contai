type Icone = { d: string; cor: string };

/**
 * Os ícones da lista inicial de categorias (ADR 0024, CategoriasIniciais.java), pelo nome. A API não guarda ícone nem
 * cor: categoria criada ou renomeada para outro nome fica com o neutro.
 */
export const ICONES_DE_CATEGORIA: ReadonlyMap<string, Icone> = new Map([
  ['Moradia', { d: 'M4 11l8-7 8 7v9h-5v-6H9v6H4z', cor: 'bg-cat-moradia' }],
  ['Mercado', { d: 'M4 9h16l-2 11H6zM8 9l3-5M16 9l-3-5', cor: 'bg-cat-mercado' }],
  [
    'Restaurantes e delivery',
    {
      d: 'M7 3v18M4 3v5a3 3 0 0 0 6 0V3M17 21v-7M17 14c-2 0-3-2-3-5s1-6 3-6z',
      cor: 'bg-cat-restaurantes',
    },
  ],
  ['Transporte', { d: 'M4 16v-4l2-6h12l2 6v4zM4 12h16M7 16v3M17 16v3', cor: 'bg-cat-transporte' }],
  [
    'Saúde',
    {
      d: 'M12 20s-8-5-8-11a4.5 4.5 0 0 1 8-2.5A4.5 4.5 0 0 1 20 9c0 6-8 11-8 11z',
      cor: 'bg-cat-saude',
    },
  ],
  ['Educação', { d: 'M2 9l10-5 10 5-10 5zM6 11v5c3 3 9 3 12 0v-5M22 9v6', cor: 'bg-cat-educacao' }],
  ['Lazer', { d: 'M4 5h16v14H4zM10 9l5 3-5 3z', cor: 'bg-cat-lazer' }],
  [
    'Assinaturas',
    { d: 'M4 6h16v14H4zM4 10h16M8 3v4M16 3v4M9 15l2 2 4-4', cor: 'bg-cat-assinaturas' },
  ],
  ['Compras pessoais', { d: 'M5 8h14l1 12H4zM9 8V7a3 3 0 0 1 6 0v1', cor: 'bg-cat-compras' }],
  ['Impostos e taxas', { d: 'M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6M9 12h6', cor: 'bg-cat-impostos' }],
  ['Salário', { d: 'M3 7h18v10H3zM12 14a2 2 0 1 0 0-4 2 2 0 0 0 0 4', cor: 'bg-cat-salario' }],
  [
    'Renda extra',
    { d: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18M12 8v8M8 12h8', cor: 'bg-cat-salario' },
  ],
  ['Rendimentos', { d: 'M4 17l5-5 4 3 7-8M15 7h5v5', cor: 'bg-cat-rendimentos' }],
  [
    'Presentes',
    {
      d: 'M5 11h14v9H5zM3 7h18v4H3zM12 7v13M12 7c-5 0-5-5-2-4 1 .5 2 4 2 4zM12 7c5 0 5-5 2-4-1 .5-2 4-2 4z',
      cor: 'bg-cat-presentes',
    },
  ],
]);

export const ICONE_NEUTRO: Icone = {
  d: 'M4 4h8l8 8-8 8-8-8zM8 8h.01',
  cor: 'bg-cat-neutra',
};
