import { render, screen } from '@testing-library/react';
import { Skeleton, SkeletonDeLista } from '@/components/ui/Skeleton';

describe('Skeleton', () => {
  it('anuncia o texto e esconde os blocos do leitor de tela', () => {
    render(<SkeletonDeLista texto="Carregando categorias…" linhas={2} />);
    const status = screen.getByRole('status');
    expect(status).toHaveTextContent(/^Carregando categorias…$/);
    const blocos = status.querySelector('[aria-hidden="true"]')!;
    expect(blocos.children).toHaveLength(2);
  });

  it('fica parado para quem pede menos movimento', () => {
    const { container } = render(<Skeleton className="h-4" />);
    expect(container.firstChild).toHaveClass('motion-reduce:animate-none', 'h-4');
  });
});
