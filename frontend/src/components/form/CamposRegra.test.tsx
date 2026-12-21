import { render, screen } from '@testing-library/react';
import { CamposRegra } from '@/components/form/CamposRegra';

const registro = (name: string) => ({ name, onChange: vi.fn(), onBlur: vi.fn(), ref: vi.fn() });

function abrir(numero: string, explicacao?: string) {
  render(
    <CamposRegra
      legenda="Quando cai"
      tipo="DIA_FIXO"
      registroTipo={registro('tipo')}
      registroNumero={registro('numero')}
      numero={numero}
      explicacao={explicacao}
    />,
  );
}

const MES_MAIS_CURTO = 'Em mês mais curto, cai no último dia.';

describe('CamposRegra', () => {
  it('não mostra o aviso do mês mais curto num dia que todo mês tem', () => {
    abrir('28');
    expect(screen.queryByText(MES_MAIS_CURTO)).not.toBeInTheDocument();
  });

  it('mostra o aviso do mês mais curto do dia 29 em diante', () => {
    abrir('31');
    expect(screen.getByText(MES_MAIS_CURTO)).toBeInTheDocument();
  });

  it('a explicação é opcional e aparece uma vez só', () => {
    abrir('10', 'Se cair em fim de semana, passa para o próximo dia útil.');
    expect(screen.getAllByRole('note')).toHaveLength(1);
  });

  it('o rótulo do último dia é curto', () => {
    abrir('');
    expect(screen.getByRole('radio', { name: 'Último dia do mês' })).toBeInTheDocument();
  });
});
