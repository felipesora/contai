import { useCallback, useEffect, useState, type ReactNode } from 'react';
import { AvisoContext } from '@/hooks/avisoContext';
import { IconeFechar } from './Icones';

const DURACAO_MS = 5000;

/**
 * Guarda o aviso acima das rotas, para ele continuar depois que a tela muda. Com o mouse ou o foco em cima, o tempo
 * para: quem lê devagar não perde a mensagem.
 */
export function AvisoProvider({ children }: { children: ReactNode }) {
  const [aviso, setAviso] = useState<{ id: number; texto: string } | null>(null);
  const [pausado, setPausado] = useState(false);

  const mostrar = useCallback(
    (texto: string) => setAviso((anterior) => ({ id: (anterior?.id ?? 0) + 1, texto })),
    [],
  );
  const fechar = () => {
    setAviso(null);
    setPausado(false);
  };

  useEffect(() => {
    if (!aviso || pausado) return;
    const tempo = setTimeout(() => setAviso(null), DURACAO_MS);
    return () => clearTimeout(tempo);
  }, [aviso, pausado]);

  return (
    <AvisoContext value={mostrar}>
      {children}
      <div
        onMouseEnter={() => setPausado(true)}
        onMouseLeave={() => setPausado(false)}
        onFocus={() => setPausado(true)}
        onBlur={() => setPausado(false)}
        className={
          aviso
            ? 'fixed bottom-[calc(5.5rem+env(safe-area-inset-bottom))] left-1/2 z-40 flex w-max max-w-[calc(100%-2rem)] -translate-x-1/2 items-center gap-2 rounded-card border border-aviso-borda bg-aviso py-1 pr-1 pl-4 text-sm font-medium text-white shadow-xl md:bottom-6'
            : 'sr-only'
        }
      >
        {/* Fica na página mesmo vazio: o leitor de tela só anuncia o que muda numa região que já existia */}
        <p role="status" className="min-w-0 break-words">
          {/* A key anuncia de novo quando o texto se repete */}
          {aviso && <span key={aviso.id}>{aviso.texto}</span>}
        </p>
        {aviso && (
          <button
            type="button"
            aria-label="Fechar aviso"
            onClick={fechar}
            className="grid size-11 shrink-0 place-items-center rounded-campo hover:bg-menu-ativo focus-visible:outline-destaque"
          >
            <IconeFechar />
          </button>
        )}
      </div>
    </AvisoContext>
  );
}
