import { act, render, screen } from '@testing-library/react';
import { Valor } from '@/components/ui/Valor';
import { ocultarValores } from '@/lib/valoresOcultos';

afterEach(() => act(() => ocultarValores(false)));

describe('Valor', () => {
  it('com sinal, a receita ganha "+" e fica verde', () => {
    render(<Valor valor="500.00" tom="receita" comSinal />);
    expect(screen.getByText('+R$ 500,00')).toHaveClass('text-sucesso');
  });

  it('a despesa fica vermelha e com "-"', () => {
    render(<Valor valor="-80.00" tom="despesa" comSinal />);
    expect(screen.getByText('-R$ 80,00')).toHaveClass('text-erro');
  });

  it('o total de despesas zerado fica na cor do texto', () => {
    render(<Valor valor="0.00" tom="despesa" />);
    expect(screen.getByText('R$ 0,00')).not.toHaveClass('text-erro');
  });

  it('neutro, o negativo fica na cor do texto', () => {
    render(<Valor valor="-80.00" tom="neutro" />);
    expect(screen.getByText('-R$ 80,00')).not.toHaveClass('text-erro');
  });

  it('oculto, a cor não conta se houve gasto nem se o saldo é negativo', () => {
    act(() => ocultarValores(true));
    const classe = (valor: string, tom?: 'despesa') => {
      const { container, unmount } = render(<Valor valor={valor} tom={tom} />);
      const { className } = container.firstElementChild!;
      unmount();
      return className;
    };

    expect(classe('-80.00', 'despesa')).toContain('text-erro');
    expect(classe('0.00', 'despesa')).toBe(classe('-80.00', 'despesa'));
    expect(classe('-80.00')).toBe(classe('80.00'));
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
