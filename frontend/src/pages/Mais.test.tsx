import { screen, within } from '@testing-library/react';
import { Mais } from '@/pages/Mais';
import { renderComApp } from '@/test/renderComApp';

it('leva às telas que não cabem na barra do celular, na ordem', () => {
  renderComApp(<Mais itensExtras={[]} sair={null} />);
  const links = within(screen.getByRole('list', { name: 'Outras telas' })).getAllByRole('link');
  expect(links.map((link) => link.textContent)).toEqual([
    'Contas',
    'Investimentos',
    'Recorrências',
    'Posso comprar?',
    'Categorias',
  ]);
});
