import { LinkTexto } from '@/components/ui/LinkTexto';
import { TituloPagina } from '@/components/ui/TituloPagina';

export function NaoEncontrada() {
  return (
    <section className="space-y-2">
      <TituloPagina titulo="Página não encontrada" />
      <h1 className="text-2xl font-bold">Página não encontrada</h1>
      <p className="text-texto-suave">O endereço acessado não existe.</p>
      <LinkTexto to="/">Voltar ao Dashboard</LinkTexto>
    </section>
  );
}
