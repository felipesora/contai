import { useId, type ReactNode } from 'react';
import { IconeLua, IconeSol } from '@/components/ui/Icones';
import { useTema } from '@/hooks/useTema';
import type { Tema } from '@/lib/tema';

type Metade = { fundo: string; caixa: string; icone?: ReactNode };

const CLARO: Metade = { fundo: 'bg-mini-claro', caixa: 'bg-mini-claro-caixa text-mini-escuro' };
const ESCURO: Metade = { fundo: 'bg-mini-escuro', caixa: 'bg-mini-escuro-caixa text-mini-claro' };

/** As duas metades da miniatura. "Sistema" e "Horário" misturam os temas; o sol e a lua separam os dois. */
const OPCOES: { tema: Tema; nome: string; metades: [Metade, Metade] }[] = [
  { tema: 'claro', nome: 'Claro', metades: [CLARO, CLARO] },
  { tema: 'escuro', nome: 'Escuro', metades: [ESCURO, ESCURO] },
  { tema: 'sistema', nome: 'Sistema', metades: [CLARO, ESCURO] },
  {
    tema: 'horario',
    nome: 'Horário',
    metades: [
      { ...CLARO, icone: <IconeSol /> },
      { ...ESCURO, icone: <IconeLua /> },
    ],
  },
];

/** Escolher já aplica e salva. São rádios, e não botões, para as setas do teclado funcionarem. */
export function EscolhaDeTema() {
  const { tema: atual, escolherTema } = useTema();
  const nomeDoGrupo = useId();
  const idDica = useId();
  return (
    <fieldset aria-describedby={idDica}>
      <legend className="sr-only">Tema</legend>
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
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
                <span className={`grid h-5.5 place-items-center rounded-md ${esquerda.caixa}`}>
                  {esquerda.icone}
                </span>
                <span className="mt-2 block h-1.5 w-3/5 rounded-full bg-destaque" />
              </span>
              <span className={`flex-1 p-1.5 sm:p-2.5 ${direita.fundo}`}>
                <span className={`grid h-5.5 place-items-center rounded-md ${direita.caixa}`}>
                  {direita.icone}
                </span>
              </span>
            </span>
            {nome}
          </label>
        ))}
      </div>
      <p id={idDica} className="mt-2 text-sm text-texto-suave">
        Em Sistema, o ContAI acompanha o tema do seu aparelho. Em Horário, fica claro das 6h às 18h
        e escuro à noite.
      </p>
    </fieldset>
  );
}
