import type { ReactNode } from 'react';
import { Botao } from '@/components/ui/Botao';

type Props = { enviando: boolean; textoEnviando: string; children: ReactNode };

export function BotaoEnviar({ enviando, textoEnviando, children }: Props) {
  return (
    <Botao type="submit" carregando={enviando} textoCarregando={textoEnviando} className="mt-1.5">
      {children}
    </Botao>
  );
}
