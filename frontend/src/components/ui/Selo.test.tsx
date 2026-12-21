import { render, screen } from '@testing-library/react';
import { Selo } from '@/components/ui/Selo';

it('a situação vai escrita, com a cor do tom', () => {
  render(<Selo tom="erro">Atrasado</Selo>);
  expect(screen.getByText('Atrasado')).toHaveClass('text-erro', 'bg-erro-fundo');
});
