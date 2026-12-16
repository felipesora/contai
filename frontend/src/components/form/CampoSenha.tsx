import { useState, type ComponentProps } from 'react';
import { Campo } from './Campo';

type Props = Omit<ComponentProps<typeof Campo>, 'type' | 'acaoNoCampo'>;

/** Campo de senha com botão de mostrar/ocultar. Cada campo começa oculto e alterna sozinho. */
export function CampoSenha(props: Props) {
  const [visivel, setVisivel] = useState(false);

  return (
    <Campo
      {...props}
      type={visivel ? 'text' : 'password'}
      acaoNoCampo={
        <button
          // type="button": sem isso, o clique enviaria o formulário
          type="button"
          aria-label={visivel ? 'Ocultar senha' : 'Mostrar senha'}
          aria-pressed={visivel}
          onClick={() => setVisivel((atual) => !atual)}
          className="flex size-11 items-center justify-center rounded-campo text-texto-suave hover:text-texto"
        >
          {visivel ? <IconeOlhoRiscado /> : <IconeOlho />}
        </button>
      }
    />
  );
}

const PROPS_ICONE = {
  width: 20,
  height: 20,
  viewBox: '0 0 24 24',
  fill: 'none',
  stroke: 'currentColor',
  strokeWidth: 2,
  strokeLinecap: 'round',
  strokeLinejoin: 'round',
  'aria-hidden': true,
} as const;

function IconeOlho() {
  return (
    <svg {...PROPS_ICONE}>
      <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z" />
      <circle cx="12" cy="12" r="3" />
    </svg>
  );
}

function IconeOlhoRiscado() {
  return (
    <svg {...PROPS_ICONE}>
      <path d="M10.6 5.1A10.4 10.4 0 0 1 12 5c6.5 0 10 7 10 7a17.6 17.6 0 0 1-2.2 3.1" />
      <path d="M6.6 6.6C3.9 8.4 2 12 2 12s3.5 7 10 7a9.7 9.7 0 0 0 5.4-1.6" />
      <path d="M9.9 9.9a3 3 0 0 0 4.2 4.2" />
      <path d="m2 2 20 20" />
    </svg>
  );
}
