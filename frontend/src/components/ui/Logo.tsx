import logoBranco from '@/assets/marca/contai-logo-branco.png';
import logoVerde from '@/assets/marca/contai-logo-verde.png';
import { useTema } from '@/hooks/useTema';

type Variante = 'clara' | 'escura';

const ARQUIVOS: Record<Variante, string> = {
  clara: logoBranco,
  escura: logoVerde,
};

type Props = { variante?: Variante; className?: string };

/** Sem `variante`, acompanha o tema: a petróleo some no fundo escuro. */
export function Logo({ variante, className = 'h-10' }: Props) {
  const { temaVisivel } = useTema();
  const arquivo = ARQUIVOS[variante ?? (temaVisivel === 'escuro' ? 'clara' : 'escura')];
  return <img src={arquivo} alt="ContAI" className={`w-auto self-start ${className}`} />;
}

type PropsAnel = { className?: string };

/*
 * O "C" da marca desenhado em SVG, para escalar sem perder nitidez no fundo do login. Mesmo desenho
 * do contai-icone-c.png: o anel começa no canto inferior direito (rotate 45) e corre no sentido
 * horário. Circunferência = 2 x π x 24 ≈ 150,8.
 * - Petróleo (aqui branco): 207° → 150,8 x 207/360 ≈ 86,7.
 * - Coral: 57°, começando 213° depois do início → comprimento 23,9, deslocamento -89,2.
 */
export function AnelDaMarca({ className }: PropsAnel) {
  return (
    <svg viewBox="0 0 64 64" aria-hidden="true" className={className}>
      <circle
        cx="32"
        cy="32"
        r="24"
        fill="none"
        strokeWidth="12.8"
        strokeDasharray="86.7 151"
        transform="rotate(45 32 32)"
        className="stroke-white"
      />
      <circle
        cx="32"
        cy="32"
        r="24"
        fill="none"
        strokeWidth="12.8"
        strokeDasharray="23.9 151"
        strokeDashoffset="-89.2"
        transform="rotate(45 32 32)"
        className="stroke-destaque"
      />
    </svg>
  );
}
