import { useId } from 'react';
import { useTema } from '@/hooks/useTema';
import type { Tema } from '@/lib/tema';

const CLARO = { fundo: 'bg-mini-claro', caixa: 'bg-mini-claro-caixa' };
const ESCURO = { fundo: 'bg-mini-escuro', caixa: 'bg-mini-escuro-caixa' };

/** As duas metades da miniatura: só "Sistema" mistura os temas. */
const OPCOES: { tema: Tema; nome: string; metades: [typeof CLARO, typeof CLARO] }[] = [
  { tema: 'claro', nome: 'Claro', metades: [CLARO, CLARO] },
  { tema: 'escuro', nome: 'Escuro', metades: [ESCURO, ESCURO] },
  { tema: 'sistema', nome: 'Sistema', metades: [CLARO, ESCURO] },
];

/** Escolher já aplica e salva. São rádios, e não botões, para as setas do teclado funcionarem. */
export function EscolhaDeTema() {
  const { tema: atual, escolherTema } = useTema();
  const nomeDoGrupo = useId();
  const idDica = useId();
  return (
    <fieldset aria-describedby={idDica}>
      <legend className="sr-only">Tema</legend>
      <div className="grid grid-cols-3 gap-3">
        {OPCOES.map(({ tema, nome, metades: [esquerda, direita] }) => (
          <label
            key={tema}
            className="relative cursor-pointer rounded-card border-2 border-borda p-2 pb-2.5 text-center text-sm font-semibold has-checked:border-marca has-checked:text-marca has-focus-visible:ring-3 has-focus-visible:ring-marca/40"
          >
            <input
              type="radio"
              name={nomeDoGrupo}
              checked={atual === tema}
              onChange={() => escolherTema(tema)}
              className="sr-only"
            />
            <span
              aria-hidden="true"
              className="mb-2 flex h-19 overflow-hidden rounded-campo border border-borda"
            >
              <span className={`flex-1 p-1.5 sm:p-2.5 ${esquerda.fundo}`}>
                <span className={`block h-5.5 rounded-md ${esquerda.caixa}`} />
                <span className="mt-2 block h-1.5 w-3/5 rounded-full bg-destaque" />
              </span>
              <span className={`flex-1 p-1.5 sm:p-2.5 ${direita.fundo}`}>
                <span className={`block h-5.5 rounded-md ${direita.caixa}`} />
              </span>
            </span>
            {nome}
          </label>
        ))}
      </div>
      <p id={idDica} className="mt-2 text-sm text-texto-suave">
        Em Sistema, o ContAI acompanha o tema do seu aparelho.
      </p>
    </fieldset>
  );
}
