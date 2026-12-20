import type { ReactNode } from 'react';
import { Valor } from '@/components/ui/Valor';
import type { Recorrencia } from '@/features/recorrencia/api/recorrencias';
import { descreverQuando } from '@/features/recorrencia/lib/descricoes';

/** Classe dos botões de ação de cada linha, sempre visíveis para funcionar no celular. */
export const ACAO_DA_LINHA =
  'inline-flex size-10 items-center justify-center rounded-campo text-texto-suave transition-colors hover:bg-fundo hover:text-texto';

type Props = { recorrencia: Recorrencia; detalhe?: ReactNode; acoes: ReactNode };

export function LinhaRecorrencia({ recorrencia, detalhe, acoes }: Props) {
  const { nome, valor, conta, cartao, categoria } = recorrencia;
  return (
    <li className="flex items-center gap-3 p-4">
      <div className="min-w-0 flex-1 space-y-1">
        <div className="flex items-baseline justify-between gap-3">
          <p className="font-medium">{nome}</p>
          <Valor valor={valor} className="shrink-0 font-semibold" />
        </div>
        <p className="text-sm text-texto-suave">
          <span className="first-letter:uppercase inline-block">
            {descreverQuando(recorrencia)}
          </span>
          {' · '}
          {(conta ?? cartao)?.nome} · {categoria?.nome ?? 'Sem categoria'}
        </p>
        {/* A encerrada não se edita: não há outra conta para escolher */}
        {conta?.arquivada && !recorrencia.encerrada && (
          <p className="text-sm font-medium text-alerta">Conta arquivada. Escolha outra.</p>
        )}
        {detalhe}
      </div>
      <div className="flex shrink-0">{acoes}</div>
    </li>
  );
}
