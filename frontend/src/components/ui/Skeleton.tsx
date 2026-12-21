import { Card } from './Card';

/** Um bloco no lugar de um conteúdo que ainda vem. O tamanho vem de quem usa, no formato do conteúdo. */
export function Skeleton({ className = '' }: { className?: string }) {
  return (
    <div
      aria-hidden="true"
      className={`animate-pulse rounded-campo bg-trilho motion-reduce:animate-none ${className}`}
    />
  );
}

type Props = { texto: string; linhas?: number };

/** Uma lista carregando. Os blocos são só visuais: o leitor de tela ouve o texto. */
export function SkeletonDeLista({ texto, linhas = 4 }: Props) {
  return (
    <div role="status">
      <span className="sr-only">{texto}</span>
      <Card aria-hidden="true" className="divide-y divide-borda">
        {Array.from({ length: linhas }, (_, i) => (
          <div key={i} className="flex items-center gap-3 px-4 py-3">
            <Skeleton className="size-10 shrink-0" />
            <Skeleton className="h-4 w-2/5" />
            <Skeleton className="ml-auto h-4 w-20" />
          </div>
        ))}
      </Card>
    </div>
  );
}
