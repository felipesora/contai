import type { ReactNode } from 'react';
import { useLocation } from 'react-router-dom';
import { AnelDaMarca, Logo } from '@/components/ui/Logo';
import { TituloPagina } from '@/components/ui/TituloPagina';
import { telaSempreClara } from '@/lib/tema';

type Props = {
  titulo: string;
  subtitulo: string;
  chamada?: string;
  descricao?: string;
  children: ReactNode;
};

export function LayoutAuth({
  titulo,
  subtitulo,
  chamada = 'Suas finanças, com inteligência.',
  descricao = 'Contas, cartões e investimentos num lugar só, com o saldo previsto para o fim do mês.',
  children,
}: Props) {
  const sempreClara = telaSempreClara(useLocation().pathname);

  return (
    <div className="min-h-dvh lg:flex">
      <TituloPagina titulo={titulo} />

      <aside className="relative hidden overflow-hidden bg-petroleo px-18 py-16 lg:flex lg:w-1/2 lg:flex-col">
        <AnelDaMarca className="absolute -right-45 -bottom-45 size-140 opacity-12" />
        <Logo variante="clara" className="h-13.5" />
        <div className="relative mt-auto max-w-120 space-y-5">
          <p className="text-5xl leading-[1.1] font-extrabold tracking-tight text-white">
            {chamada}
          </p>
          <p className="text-lg leading-relaxed text-marca-clara">{descricao}</p>
        </div>
        <p className="relative mt-16 text-sm text-marca-suave">
          © {new Date().getFullYear()} ContAI
        </p>
      </aside>

      <main className="flex min-h-dvh flex-1 items-center justify-center pt-[max(3rem,env(safe-area-inset-top)+1rem)] pr-[max(1.5rem,env(safe-area-inset-right))] pb-12 pl-[max(1.5rem,env(safe-area-inset-left))]">
        <div className="w-full max-w-100 space-y-6">
          <Logo variante={sempreClara ? 'escura' : undefined} className="mb-10 h-11 lg:hidden" />
          <header className="space-y-2">
            <h1 className="text-3xl font-extrabold tracking-tight">{titulo}</h1>
            <p className="text-texto-suave">{subtitulo}</p>
          </header>
          {children}
        </div>
      </main>
    </div>
  );
}
