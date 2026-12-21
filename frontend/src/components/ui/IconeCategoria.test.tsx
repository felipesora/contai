import { render } from '@testing-library/react';
import { IconeCategoria } from '@/components/ui/IconeCategoria';
import { ICONE_NEUTRO } from '@/lib/iconesDeCategoria';

// A mesma lista de CategoriasIniciais.java (ADR 0024)
const INICIAIS = [
  'Moradia',
  'Mercado',
  'Restaurantes e delivery',
  'Transporte',
  'Saúde',
  'Educação',
  'Lazer',
  'Assinaturas',
  'Compras pessoais',
  'Impostos e taxas',
  'Salário',
  'Renda extra',
  'Rendimentos',
  'Presentes',
];

const desenho = (nome: string | null) => {
  const { container } = render(<IconeCategoria nome={nome} />);
  expect(container.firstChild).toHaveAttribute('aria-hidden', 'true');
  return container.querySelector('path')!.getAttribute('d');
};

describe('IconeCategoria', () => {
  it('cada categoria inicial tem um desenho só dela', () => {
    const desenhos = INICIAIS.map(desenho);
    expect(desenhos).not.toContain(ICONE_NEUTRO.d);
    expect(new Set(desenhos).size).toBe(INICIAIS.length);
  });

  it.each(['Academia', 'Mercado do bairro', null])('%s usa o neutro', (nome) => {
    expect(desenho(nome)).toBe(ICONE_NEUTRO.d);
  });
});
