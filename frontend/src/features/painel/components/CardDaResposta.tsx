import type { RespostaPrincipal } from '@/features/painel/lib/textosPossoComprar';

const ESTILOS = {
  marca: { caixa: 'bg-petroleo', texto: 'text-marca-clara' },
  erro: { caixa: 'bg-erro-escuro', texto: 'text-erro-escuro-texto' },
};

/** Se a compra cabe, em uma frase. As cores são as mesmas nos dois temas. */
export function CardDaResposta({ titulo, texto, tom }: RespostaPrincipal) {
  return (
    <div className={`space-y-2.5 rounded-card p-5 text-white sm:p-6 ${ESTILOS[tom].caixa}`}>
      <h2 className="text-2xl leading-tight font-bold tracking-tight break-words sm:text-3xl">
        {titulo}
      </h2>
      <p className={`max-w-[62ch] ${ESTILOS[tom].texto}`}>{texto}</p>
    </div>
  );
}
