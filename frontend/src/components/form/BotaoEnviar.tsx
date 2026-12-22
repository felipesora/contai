import type { ReactNode } from 'react';
import { Botao } from '@/components/ui/Botao';

type Props = {
  enviando: boolean;
  textoEnviando: string;
  disabled?: boolean;
  children: ReactNode;
};

export function BotaoEnviar({ enviando, textoEnviando, disabled, children }: Props) {
  return (
    <Botao
      type="submit"
      disabled={disabled}
      carregando={enviando}
      textoCarregando={textoEnviando}
      className="mt-1.5"
    >
      {children}
    </Botao>
  );
}
