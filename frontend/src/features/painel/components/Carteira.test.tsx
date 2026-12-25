import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Carteira } from '@/features/painel/components/Carteira';
import type { AparenciaDaCarteira } from '@/features/painel/lib/carteira';

const botao = () => screen.getByRole('button', { name: 'Balançar a carteira' });
const desenho = () => botao().querySelector('svg')!;
const partes = () =>
  [...desenho().querySelectorAll<SVGElement>('[data-parte]')].map((parte) => parte.dataset.parte);

describe('Carteira', () => {
  it.each<[AparenciaDaCarteira, string[]]>([
    ['cheia', ['notas']],
    ['paga', ['notas', 'selo-paga']],
    ['conta', ['conta', 'selo-conta']],
    ['vazia', ['vazio']],
  ])('%s mostra só as partes dela', (aparencia, esperadas) => {
    render(<Carteira aparencia={aparencia} />);
    expect(partes()).toEqual(esperadas);
  });

  it('o desenho fica fora do leitor de tela', () => {
    render(<Carteira aparencia="cheia" />);
    expect(desenho()).toHaveAttribute('aria-hidden', 'true');
  });

  it('cada clique recomeça o balanço, sem tirar o foco do botão', async () => {
    render(<Carteira aparencia="conta" />);
    const botaoInicial = botao();
    const parado = desenho();
    expect(parado).not.toHaveClass('motion-safe:animate-carteira-balanca');

    await userEvent.click(botaoInicial);
    const primeiro = desenho();
    expect(primeiro).not.toBe(parado);
    expect(primeiro).toHaveClass('motion-safe:animate-carteira-balanca');

    await userEvent.keyboard('{Enter}');
    expect(desenho()).not.toBe(primeiro);
    expect(botao()).toBe(botaoInicial);
    expect(botaoInicial).toHaveFocus();
  });

  it('a aparência nova faz a entrada, mesmo depois de um clique', async () => {
    const { rerender } = render(<Carteira aparencia="conta" />);
    await userEvent.click(botao());

    rerender(<Carteira aparencia="paga" />);
    expect(desenho()).not.toHaveClass('motion-safe:animate-carteira-balanca');
    expect(desenho().querySelector('[data-parte="selo-paga"]')).toHaveClass(
      'motion-safe:animate-carteira-selo',
    );
    expect(botao()).toHaveFocus();
  });

  it('não refaz a entrada quando a aparência continua a mesma', () => {
    const { rerender } = render(<Carteira aparencia="cheia" />);
    const antes = desenho();
    rerender(<Carteira aparencia="cheia" />);
    expect(desenho()).toBe(antes);
  });
});
