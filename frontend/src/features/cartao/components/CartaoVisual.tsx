import { useSessao } from '@/features/auth/hooks/useSessao';
import { FORMAS, visualDoCartao } from '@/features/cartao/lib/visualDoCartao';

type Props = {
  nome: string;
  /** Já escritos: "dia 3", "4º dia útil", "último dia". */
  fecha: string;
  vence: string;
};

/**
 * O desenho do cartão, com as cores do banco que está no nome. Só enfeite para o leitor de tela: o que ele diz
 * precisa estar escrito ao lado. Os tamanhos são em cqw para tudo crescer junto com a largura.
 */
export function CartaoVisual({ nome, fecha, vence }: Props) {
  const { data: usuario } = useSessao();
  const { fundo, tinta, cor1, cor2, desenho } = visualDoCartao(nome);
  const [forma1, forma2] = FORMAS[desenho];
  return (
    <div aria-hidden="true" className="@container w-full">
      <div
        className="relative aspect-[1.586] w-full overflow-hidden rounded-[4.6cqw] shadow-[0_2px_4px_rgb(10_25_30/0.14),0_14px_30px_rgb(10_25_30/0.2)] transition-colors duration-300 motion-reduce:transition-none"
        style={{ backgroundColor: fundo, color: tinta }}
      >
        <svg
          viewBox="0 0 342 216"
          preserveAspectRatio="none"
          className="absolute inset-0 size-full"
        >
          <path d={forma1} fill={cor1} />
          <path d={forma2} fill={cor2} />
          <path d="M0 0H342V70C230 50 110 100 0 150Z" fill="#ffffff" fillOpacity="0.07" />
        </svg>
        <div className="absolute inset-0 flex flex-col justify-between px-[7cqw] pt-[6.4cqw] pb-[6cqw]">
          <div className="flex items-start justify-between gap-[4cqw]">
            <p className="line-clamp-2 min-w-0 text-[6.6cqw] leading-[1.15] font-bold tracking-tight wrap-anywhere">
              {nome.trim() || 'Nome do cartão'}
            </p>
            <Aproximacao />
          </div>
          <Chip />
          <div className="flex items-end justify-between gap-[4cqw] leading-[1.3]">
            <p className="min-w-0 truncate text-[4.3cqw] font-medium">{usuario?.nome}</p>
            <div className="flex shrink-0 gap-[5cqw]">
              <Data rotulo="Fecha" valor={fecha} />
              <Data rotulo="Vence" valor={vence} />
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

function Data({ rotulo, valor }: { rotulo: string; valor: string }) {
  return (
    <div>
      <p className="text-[3.5cqw]">{rotulo}</p>
      <p className="text-[4.3cqw] font-semibold whitespace-nowrap">{valor}</p>
    </div>
  );
}

function Aproximacao() {
  return (
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2.2"
      strokeLinecap="round"
      className="size-[7.6cqw] shrink-0"
    >
      <path d="M6 9.5a5 5 0 0 1 0 5M10 7a10 10 0 0 1 0 10M14 4.5a15 15 0 0 1 0 15" />
    </svg>
  );
}

function Chip() {
  return (
    <svg viewBox="0 0 44 34" stroke="#a98738" className="h-[9.9cqw] w-[12.8cqw]">
      <rect x="0.5" y="0.5" width="43" height="33" rx="6" fill="#e6c878" />
      <path
        d="M0.5 12H14V22H0.5M43.5 12H30V22H43.5M14 12C14 6 17 5 17 0.5M30 12C30 6 27 5 27 0.5M14 22C14 28 17 29 17 33.5M30 22C30 28 27 29 27 33.5"
        fill="none"
        strokeWidth="1.3"
      />
    </svg>
  );
}
