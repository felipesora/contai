import { render, screen } from '@testing-library/react';
import { Campo } from './Campo';

describe('Campo', () => {
  it('sem sugestões do navegador por padrão', () => {
    render(<Campo rotulo="Valor" />);
    expect(screen.getByLabelText('Valor')).toHaveAttribute('autocomplete', 'off');
  });

  it('quem passa o seu autoComplete, como login e senha, continua mandando', () => {
    render(<Campo rotulo="E-mail" autoComplete="email" />);
    expect(screen.getByLabelText('E-mail')).toHaveAttribute('autocomplete', 'email');
  });
});
