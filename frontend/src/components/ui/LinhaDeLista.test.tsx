import { render, screen } from '@testing-library/react';
import { LinhaDeLista } from '@/components/ui/LinhaDeLista';

describe('LinhaDeLista', () => {
  it('mostra ícone, título, detalhe, valor e ações, nessa ordem de leitura', () => {
    render(
      <ul>
        <LinhaDeLista
          icone={<span>ícone</span>}
          titulo="Padaria"
          detalhe="Mercado"
          valor="-R$ 20,00"
          acoes={<button type="button">Excluir</button>}
        />
      </ul>,
    );
    expect(screen.getByRole('listitem')).toHaveTextContent(
      /^íconePadariaMercado-R\$ 20,00Excluir$/,
    );
    expect(screen.getByRole('button', { name: 'Excluir' })).toBeInTheDocument();
  });

  it('põe o rodapé depois das ações', () => {
    render(
      <ul>
        <LinhaDeLista titulo="Aluguel" valor="-R$ 1.500,00" acoes="Ações" rodape="Paguei" />
      </ul>,
    );
    expect(screen.getByRole('listitem')).toHaveTextContent(/^Aluguel-R\$ 1\.500,00AçõesPaguei$/);
  });

  it('só com o título, não deixa caixas vazias', () => {
    render(
      <ul>
        <LinhaDeLista titulo="Padaria" />
      </ul>,
    );
    expect(screen.getByRole('listitem').children).toHaveLength(1);
  });
});
