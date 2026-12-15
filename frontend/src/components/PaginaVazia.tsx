import { TituloPagina } from '@/components/ui/TituloPagina';

/** Placeholder para páginas que ainda não foram implementadas. */
export function PaginaVazia({ titulo }: { titulo: string }) {
  return (
    <section>
      <TituloPagina titulo={titulo} />
      <h1 className="text-2xl font-bold">{titulo}</h1>
      <p className="mt-2 text-texto-suave">Em construção.</p>
    </section>
  );
}
