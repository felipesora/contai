import type { ReactNode } from 'react';
import { SeletorMes } from '@/components/layout/SeletorMes';
import { BotaoOcultarValores } from '@/components/ui/BotaoOcultarValores';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { TituloPagina } from '@/components/ui/TituloPagina';

type Props = {
  titulo: string;
  subtitulo?: ReactNode;
  voltarPara?: string;
  acoes?: ReactNode;
  /** Só nas telas em que o mês muda o que aparece; nas outras, o seletor não faria nada. */
  comMes?: boolean;
  /** Telas que mostram dinheiro ganham o botão de ocultar os valores. As com mês sempre mostram. */
  comValores?: boolean;
};

export function CabecalhoTela({
  titulo,
  subtitulo,
  voltarPara,
  acoes,
  comMes = false,
  comValores = comMes,
}: Props) {
  return (
    <header className="space-y-3">
      <TituloPagina titulo={titulo} />
      {voltarPara && (
        <LinkTexto to={voltarPara} className="text-sm">
          ← Voltar
        </LinkTexto>
      )}
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div className="min-w-0 space-y-1">
          <h1 className="text-2xl font-bold break-words">{titulo}</h1>
          {subtitulo && <p className="text-texto-suave">{subtitulo}</p>}
        </div>
        {(comMes || comValores || acoes) && (
          <div className="flex flex-wrap items-center gap-2">
            {comMes && <SeletorMes />}
            {comValores && <BotaoOcultarValores />}
            {acoes}
          </div>
        )}
      </div>
    </header>
  );
}
