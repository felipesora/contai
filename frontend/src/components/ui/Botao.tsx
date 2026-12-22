import type { ComponentProps } from 'react';

type Variante = 'primario' | 'secundario' | 'perigo';

const ESTILOS: Record<Variante, string> = {
  primario: 'bg-botao text-white hover:bg-botao-escuro',
  secundario: 'bg-marca-fundo text-marca hover:bg-borda',
  perigo: 'bg-perigo text-white hover:bg-perigo/90',
};

type Props = ComponentProps<'button'> & {
  variante?: Variante;
  carregando?: boolean;
  textoCarregando?: string;
};

export function Botao({
  variante = 'primario',
  carregando = false,
  textoCarregando,
  type = 'button',
  disabled,
  className = '',
  children,
  ...props
}: Props) {
  return (
    <button
      type={type}
      disabled={disabled || carregando}
      className={`h-11 w-full rounded-campo text-base font-semibold transition-colors disabled:cursor-wait disabled:opacity-70 ${ESTILOS[variante]} ${className}`}
      {...props}
    >
      {carregando && textoCarregando ? textoCarregando : children}
    </button>
  );
}
