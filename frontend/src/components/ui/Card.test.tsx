import { render, screen } from '@testing-library/react';
import { Link, MemoryRouter } from 'react-router-dom';
import { Card } from '@/components/ui/Card';

describe('Card', () => {
  it('vira o elemento pedido, com o nome e as classes de quem usa', () => {
    render(
      <Card como="ul" aria-label="Contas" className="divide-y">
        <li>Nubank</li>
      </Card>,
    );
    expect(screen.getByRole('list', { name: 'Contas' })).toHaveClass('rounded-card', 'divide-y');
  });

  it('aceita um componente, como o Link', () => {
    render(
      <MemoryRouter>
        <Card como={Link} to="/contas/c-1">
          Nubank
        </Card>
      </MemoryRouter>,
    );
    expect(screen.getByRole('link', { name: 'Nubank' })).toHaveAttribute('href', '/contas/c-1');
  });
});
