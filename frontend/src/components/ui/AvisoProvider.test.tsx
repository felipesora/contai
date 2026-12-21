import { act, fireEvent, render, screen } from '@testing-library/react';
import { AvisoProvider } from '@/components/ui/AvisoProvider';
import { useAviso } from '@/hooks/useAviso';

function Tela() {
  const avisar = useAviso();
  return (
    <button type="button" onClick={() => avisar('Categoria excluída.')}>
      Excluir
    </button>
  );
}

const passar = (ms: number) => act(() => vi.advanceTimersByTime(ms));
const avisar = () => fireEvent.click(screen.getByRole('button', { name: 'Excluir' }));

describe('AvisoProvider', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    render(
      <AvisoProvider>
        <Tela />
      </AvisoProvider>,
    );
  });
  afterEach(() => vi.useRealTimers());

  it('escreve numa região que já estava na página e some em 5 segundos', () => {
    const regiao = screen.getByRole('status');
    expect(regiao).toBeEmptyDOMElement();

    avisar();
    expect(regiao).toHaveTextContent('Categoria excluída.');
    passar(4999);
    expect(regiao).toHaveTextContent('Categoria excluída.');
    passar(1);
    expect(regiao).toBeEmptyDOMElement();
  });

  it('com o mouse em cima, espera; ao sair, volta a contar', () => {
    avisar();
    const caixa = screen.getByRole('status').parentElement!;
    fireEvent.mouseEnter(caixa);
    passar(20_000);
    expect(screen.getByRole('status')).toHaveTextContent('Categoria excluída.');
    fireEvent.mouseLeave(caixa);
    passar(5000);
    expect(screen.getByRole('status')).toBeEmptyDOMElement();
  });

  it('com o foco dentro, espera', () => {
    avisar();
    act(() => screen.getByRole('button', { name: 'Fechar aviso' }).focus());
    passar(20_000);
    expect(screen.getByRole('status')).toHaveTextContent('Categoria excluída.');
  });

  it('fechar tira na hora, e o próximo aviso some sozinho de novo', () => {
    avisar();
    const fechar = screen.getByRole('button', { name: 'Fechar aviso' });
    act(() => fechar.focus());
    fireEvent.click(fechar);
    expect(screen.getByRole('status')).toBeEmptyDOMElement();

    avisar();
    passar(5000);
    expect(screen.getByRole('status')).toBeEmptyDOMElement();
  });

  it('um aviso novo recomeça a contagem', () => {
    avisar();
    passar(3000);
    avisar();
    passar(3000);
    expect(screen.getByRole('status')).toHaveTextContent('Categoria excluída.');
  });
});
