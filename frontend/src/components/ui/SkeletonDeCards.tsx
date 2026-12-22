import { GRADE_DE_CARDS } from '@/lib/estilos';
import { Card } from './Card';
import { Skeleton } from './Skeleton';

/** Uma grade de cards carregando. Os blocos são só visuais: o leitor de tela ouve o texto. */
export function SkeletonDeCards({ texto, cards = 3 }: { texto: string; cards?: number }) {
  return (
    <div role="status">
      <span className="sr-only">{texto}</span>
      <div aria-hidden="true" className={GRADE_DE_CARDS}>
        {Array.from({ length: cards }, (_, i) => (
          <Card key={i} className="space-y-5 p-5">
            <div className="flex items-center gap-3">
              <Skeleton className="size-10 shrink-0" />
              <Skeleton className="h-4 w-2/5" />
            </div>
            <Skeleton className="h-7 w-1/2" />
          </Card>
        ))}
      </div>
    </div>
  );
}
