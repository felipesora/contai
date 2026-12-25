import type { ReactNode } from 'react';
import { Card } from '@/components/ui/Card';
import { Skeleton } from '@/components/ui/Skeleton';
import { GRADE_DOS_BLOCOS, GRADE_DOS_GRAFICOS, gradeDosSaldos } from '@/features/painel/lib/grades';

/** Os desenhos abaixo são só visuais: o leitor de tela ouve o texto. */
export function AreaCarregando({ texto, children }: { texto: string; children: ReactNode }) {
  return (
    <div role="status">
      <span className="sr-only">{texto}</span>
      <div aria-hidden="true">{children}</div>
    </div>
  );
}

/** Sem texto para o leitor de tela: os saldos e os vencimentos já dizem que estão carregando. */
export function EsqueletoDaCarteira() {
  return <Skeleton className="h-20 rounded-card" />;
}

export function EsqueletoDosSaldos({ comPrevisto }: { comPrevisto: boolean }) {
  return (
    <div className={gradeDosSaldos(comPrevisto)}>
      <Skeleton className={`h-40 ${comPrevisto ? 'sm:col-span-2 xl:col-span-1' : ''}`} />
      {comPrevisto && <Skeleton className="h-40" />}
      <Skeleton className="h-40" />
    </div>
  );
}

export function EsqueletoDeLinhas({ linhas = 5 }: { linhas?: number }) {
  return (
    <div className="space-y-5 py-2">
      {Array.from({ length: linhas }, (_, i) => (
        <div key={i} className="flex items-center gap-3">
          <Skeleton className="size-10 shrink-0" />
          <Skeleton className="h-4 w-2/5" />
          <Skeleton className="ml-auto h-4 w-20" />
        </div>
      ))}
    </div>
  );
}

export function EsqueletoDeBarras() {
  return (
    <div className="space-y-4">
      {Array.from({ length: 3 }, (_, i) => (
        <div key={i} className="space-y-2">
          <div className="flex justify-between gap-3">
            <Skeleton className="h-4 w-24" />
            <Skeleton className="h-4 w-20" />
          </div>
          <Skeleton className="h-3" />
        </div>
      ))}
    </div>
  );
}

export function EsqueletoDeLinhasDoAno() {
  return (
    <div className="space-y-2">
      <Skeleton className="h-14" />
      <Skeleton className="h-52" />
    </div>
  );
}

/** A tela toda, enquanto não se sabe se a pessoa já tem conta: os blocos ainda não começaram a carregar. */
export function EsqueletoDoPainel({
  comPrevisto,
  comCarteira,
}: {
  comPrevisto: boolean;
  comCarteira: boolean;
}) {
  return (
    <AreaCarregando texto="Carregando o painel…">
      <div className="space-y-5">
        {comCarteira && <EsqueletoDaCarteira />}
        <EsqueletoDosSaldos comPrevisto={comPrevisto} />
        <div className={GRADE_DOS_BLOCOS}>
          <CardVazio>
            <EsqueletoDeLinhas />
          </CardVazio>
          <CardVazio>
            <EsqueletoDeLinhas />
          </CardVazio>
        </div>
        <div className={GRADE_DOS_GRAFICOS}>
          <CardVazio>
            <EsqueletoDeBarras />
          </CardVazio>
          <CardVazio>
            <EsqueletoDeLinhasDoAno />
          </CardVazio>
        </div>
      </div>
    </AreaCarregando>
  );
}

function CardVazio({ children }: { children: ReactNode }) {
  return (
    <Card className="min-w-0 space-y-4 p-4 sm:p-5">
      <Skeleton className="h-6 w-2/5" />
      {children}
    </Card>
  );
}
