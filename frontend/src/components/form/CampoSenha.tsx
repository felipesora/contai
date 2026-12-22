import { useState, type ComponentProps } from 'react';
import { IconeOlho, IconeOlhoRiscado } from '@/components/ui/Icones';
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
