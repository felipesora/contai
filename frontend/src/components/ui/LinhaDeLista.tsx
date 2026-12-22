import type { ReactNode } from 'react';

type Props = {
  icone?: ReactNode;
  titulo: ReactNode;
  detalhe?: ReactNode;
  valor?: ReactNode;
  acoes?: ReactNode;
  /** Embaixo, na largura toda: botões com texto escrito ou o erro de uma ação da linha. */
  rodape?: ReactNode;
};

/**
 * Uma linha de lista, dentro de um `Card como="ul"`. No celular, se as ações não couberem ao lado do valor, elas
 * descem inteiras para a linha de baixo, em vez de espremer o título. O `relative` deixa um link do título cobrir a
 * linha toda (ver LinhaDaCompra).
 */
export function LinhaDeLista({ icone, titulo, detalhe, valor, acoes, rodape }: Props) {
  return (
    <li className="relative flex flex-wrap items-center gap-x-3 gap-y-1 px-4 py-3">
      {icone}
      <div className="min-w-24 flex-1">
        <div className="font-semibold break-words">{titulo}</div>
        {detalhe && <div className="text-sm text-texto-suave">{detalhe}</div>}
      </div>
      {/* Sem ações, o valor fica à direita também quando desce para a linha de baixo */}
      {valor && <div className={`shrink-0 font-semibold ${acoes ? '' : 'ml-auto'}`}>{valor}</div>}
      {acoes && <div className="-mr-2 ml-auto flex shrink-0">{acoes}</div>}
      {/* Com ícone, alinha com o título; no celular, usa o espaço todo */}
      {rodape && <div className={`w-full pt-1 ${icone ? 'sm:pl-13' : ''}`}>{rodape}</div>}
    </li>
  );
}
