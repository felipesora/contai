import logo from '@/assets/marca/contai-logo.svg';
import logoBranco from '@/assets/marca/contai-logo-branco.svg';

type Variante = 'clara' | 'escura';

const ARQUIVOS: Record<Variante, string> = {
  clara: logoBranco,
  escura: logo,
};

type Props = { variante?: Variante; className?: string };

export function Logo({ variante = 'escura', className = 'h-10' }: Props) {
  return <img src={ARQUIVOS[variante]} alt="ContAI" className={`w-auto self-start ${className}`} />;
}

type PropsAnel = { className?: string };

export function AnelDaMarca({ className }: PropsAnel) {
  return (
    <svg viewBox="0 0 64 64" aria-hidden="true" className={className}>
      <circle
        cx="32"
        cy="32"
        r="24"
        fill="none"
        strokeWidth="12"
        strokeDasharray="105 151"
        transform="rotate(45 32 32)"
        className="stroke-white"
      />
      <circle
        cx="32"
        cy="32"
        r="24"
        fill="none"
        strokeWidth="12"
        strokeDasharray="20 151"
        strokeDashoffset="-110"
        transform="rotate(45 32 32)"
        className="stroke-destaque"
      />
    </svg>
  );
}