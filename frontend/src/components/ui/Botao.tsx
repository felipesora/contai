import type { ComponentProps } from 'react';

type Variante = 'primario' | 'secundario' | 'perigo';

const ESTILOS: Record<Variante, string> = {
  primario: 'bg-marca text-white hover:bg-marca-escura',
  secundario: 'border border-borda bg-superficie text-texto hover:bg-fundo',
  perigo: 'bg-erro text-white hover:bg-erro/90',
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
      className={`h-13 w-full rounded-xl text-base font-semibold transition-colors disabled:cursor-wait disabled:opacity-70 ${ESTILOS[variante]} ${className}`}
      {...props}
    >
      {carregando && textoCarregando ? textoCarregando : children}
    </button>
  );
}
