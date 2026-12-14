import { Link, type LinkProps } from 'react-router-dom';

export function LinkTexto({ className = '', ...props }: LinkProps) {
  return (
    <Link
      className={`font-semibold text-marca underline decoration-marca/30 underline-offset-4 hover:text-texto hover:decoration-current ${className}`}
      {...props}
    />
  );
}
