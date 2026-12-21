import { render, screen } from '@testing-library/react';
import { Valor } from '@/components/ui/Valor';

describe('Valor', () => {
  it('com sinal, a receita ganha "+" e fica verde', () => {
    render(<Valor valor="500.00" tom="receita" comSinal />);
    expect(screen.getByText('+R$ 500,00')).toHaveClass('text-sucesso');
  });

  it('a despesa continua só com o "-" e na cor do texto', () => {
    render(<Valor valor="-80.00" tom="despesa" comSinal />);
    expect(screen.getByText('-R$ 80,00')).not.toHaveClass('text-erro');
  });

  it('sem tom, o negativo é saldo negativo e fica vermelho', () => {
    render(<Valor valor="-80.00" />);
    expect(screen.getByText('-R$ 80,00')).toHaveClass('text-erro');
  });

  it('com sinal, zero fica sem sinal', () => {
    render(<Valor valor="0.00" comSinal />);
    expect(screen.getByText('R$ 0,00')).toBeInTheDocument();
  });

  it('sem a prop, o positivo fica sem sinal', () => {
    render(<Valor valor="500.00" tom="receita" />);
    expect(screen.getByText('R$ 500,00')).toBeInTheDocument();
  });
});
