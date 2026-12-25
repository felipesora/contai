import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { CardDaCarteira } from '@/features/painel/components/CardDaCarteira';

function montar(textoDoBotao: string | null = 'Paguei') {
  const aoAgir = vi.fn();
  const aoFechar = vi.fn();
  render(
    <CardDaCarteira
      aparencia="conta"
      texto="Academia vence segunda-feira, R$ 119,90. Já foi paga?"
      textoDoBotao={textoDoBotao}
      aoAgir={aoAgir}
      aoFechar={aoFechar}
    />,
  );
  return { aoAgir, aoFechar };
}

const botao = (name: string) => screen.getByRole('button', { name });

describe('CardDaCarteira', () => {
  it('mostra o texto numa região com nome', () => {
    montar();
    expect(screen.getByRole('region', { name: 'Resumo das contas' })).toHaveTextContent(
      'Academia vence segunda-feira, R$ 119,90. Já foi paga?',
    );
  });

  it('sem texto de botão, só ficam a carteira e o fechar', () => {
    montar(null);
    expect(screen.getAllByRole('button')).toEqual([
      botao('Balançar a carteira'),
      botao('Fechar por hoje'),
    ]);
  });

  it('age e fecha pelo mouse', async () => {
    const { aoAgir, aoFechar } = montar();
    await userEvent.click(botao('Paguei'));
    expect(aoAgir).toHaveBeenCalledOnce();
    expect(aoFechar).not.toHaveBeenCalled();

    await userEvent.click(botao('Fechar por hoje'));
    expect(aoFechar).toHaveBeenCalledOnce();
    expect(aoAgir).toHaveBeenCalledOnce();
  });

  it('age e fecha pelo teclado, na ordem da tela', async () => {
    const { aoAgir, aoFechar } = montar();
    await userEvent.tab();
    expect(botao('Balançar a carteira')).toHaveFocus();
    await userEvent.tab();
    await userEvent.keyboard('{Enter}');
    expect(aoAgir).toHaveBeenCalledOnce();
    await userEvent.tab();
    await userEvent.keyboard(' ');
    expect(aoFechar).toHaveBeenCalledOnce();
  });

  it('balançar a carteira não age nem fecha', async () => {
    const { aoAgir, aoFechar } = montar();
    await userEvent.click(botao('Balançar a carteira'));
    expect(aoAgir).not.toHaveBeenCalled();
    expect(aoFechar).not.toHaveBeenCalled();
    expect(botao('Balançar a carteira')).toHaveFocus();
  });
});
