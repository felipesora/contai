import { useState } from 'react';
import type { AparenciaDaCarteira } from '@/features/painel/lib/carteira';

type Movimento = { dentro: string; dentroDepois: string; selo: string };

const ENTRADA: Movimento = {
  dentro: 'motion-safe:animate-carteira-entra',
  dentroDepois: 'motion-safe:animate-carteira-entra-depois',
  selo: 'motion-safe:animate-carteira-selo',
};
const BALANCO: Movimento = {
  dentro: 'motion-safe:animate-carteira-pula',
  dentroDepois: 'motion-safe:animate-carteira-pula-depois',
  selo: '',
};

/** O desenho do card da carteira. O clique só faz balançar: não muda texto nem dado. */
export function Carteira({ aparencia }: { aparencia: AparenciaDaCarteira }) {
  const [balanco, setBalanco] = useState({ aparencia, vezes: 0 });
  // A aparência nova faz a entrada, mesmo que a anterior tenha sido clicada
  if (balanco.aparencia !== aparencia) setBalanco({ aparencia, vezes: 0 });

  const balancando = balanco.vezes > 0;
  const movimento = balancando ? BALANCO : ENTRADA;

  return (
    <button
      type="button"
      aria-label="Balançar a carteira"
      onClick={() => setBalanco({ aparencia, vezes: balanco.vezes + 1 })}
      className="size-16 shrink-0 rounded-[0.875rem] [-webkit-tap-highlight-color:transparent] motion-safe:transition-transform motion-safe:duration-200 motion-safe:hover:-translate-y-0.5"
    >
      {/* A key recria o desenho, e é isso que recomeça a animação. No botão, ela faria o foco do teclado se perder */}
      <svg
        key={`${aparencia}-${balanco.vezes}`}
        viewBox="0 0 200 200"
        aria-hidden="true"
        className={`block size-full origin-[50%_86%] overflow-visible ${balancando ? 'motion-safe:animate-carteira-balanca' : ''}`}
      >
        {/* A ordem importa: o que vem antes fica atrás */}
        <rect x="26" y="50" width="136" height="60" rx="18" className="fill-carteira-tras" />
        {(aparencia === 'cheia' || aparencia === 'paga') && <Notas movimento={movimento} />}
        {aparencia === 'conta' && <ContaDePapel movimento={movimento} />}
        {aparencia === 'vazia' && <LugarVazio />}
        <Frente />
        {aparencia === 'paga' && <SeloPaga movimento={movimento} />}
        {aparencia === 'conta' && <SeloConta movimento={movimento} />}
      </svg>
    </button>
  );
}

function Notas({ movimento }: { movimento: Movimento }) {
  return (
    <g data-parte="notas">
      <g className={movimento.dentroDepois}>
        <rect x="66" y="24" width="84" height="60" rx="8" className="fill-carteira-nota-clara" />
      </g>
      <g className={movimento.dentro}>
        <rect x="52" y="34" width="92" height="60" rx="8" className="fill-carteira-nota" />
        <circle
          cx="98"
          cy="54"
          r="10"
          strokeWidth="4"
          opacity=".75"
          className="fill-none stroke-white"
        />
      </g>
    </g>
  );
}

function ContaDePapel({ movimento }: { movimento: Movimento }) {
  return (
    <g data-parte="conta" className={movimento.dentro}>
      <path
        d="M56 16H132V96H56Z"
        strokeWidth="3"
        strokeLinejoin="round"
        className="fill-carteira-papel stroke-carteira-papel-borda"
      />
      <path
        d="M68 32H98M68 46H120"
        strokeWidth="6"
        strokeLinecap="round"
        className="stroke-carteira-papel-linha"
      />
    </g>
  );
}

function LugarVazio() {
  return (
    <rect
      data-parte="vazio"
      x="52"
      y="30"
      width="92"
      height="50"
      rx="8"
      strokeWidth="4.5"
      strokeDasharray="9 9"
      strokeLinecap="round"
      opacity=".7"
      className="fill-none stroke-carteira"
    />
  );
}

/** A frente com a costura e o fecho. */
function Frente() {
  return (
    <>
      <rect x="26" y="66" width="148" height="102" rx="20" className="fill-carteira" />
      <path
        d="M44 82H156"
        strokeWidth="3.5"
        strokeDasharray="8 8"
        strokeLinecap="round"
        opacity=".35"
        className="stroke-white"
      />
      <path d="M174 98H140a19 19 0 0 0 0 38H174Z" className="fill-destaque" />
      <circle cx="143" cy="117" r="6.5" className="fill-white" />
    </>
  );
}

/* A borda dos selos tem a cor do fundo do card. O fill-box faz o selo crescer a partir do próprio centro. */
const SELO = 'origin-center [transform-box:fill-box]';
const FUNDO_DO_SELO = 'stroke-marca-fundo stroke-6';

function SeloPaga({ movimento }: { movimento: Movimento }) {
  return (
    <g data-parte="selo-paga" className={`${SELO} ${movimento.selo}`}>
      <circle cx="164" cy="54" r="24" className={`fill-carteira-nota ${FUNDO_DO_SELO}`} />
      <path
        d="M154.6 54L161.4 60.8L174.2 46.4"
        strokeWidth="7"
        strokeLinecap="round"
        strokeLinejoin="round"
        className="fill-none stroke-white"
      />
    </g>
  );
}

function SeloConta({ movimento }: { movimento: Movimento }) {
  return (
    <g data-parte="selo-conta" className={`${SELO} ${movimento.selo}`}>
      <circle cx="164" cy="48" r="24" className={`fill-destaque ${FUNDO_DO_SELO}`} />
      <path
        d="M164 37v12M164 58v.1"
        strokeWidth="6.5"
        strokeLinecap="round"
        className="stroke-destaque-texto"
      />
    </g>
  );
}
