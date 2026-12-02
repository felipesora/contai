import { render, screen } from '@testing-library/react';
import App from './App';

it('renderiza o título', () => {
  render(<App />);
  expect(screen.getByRole('heading', { name: 'ContAI' })).toBeInTheDocument();
});
