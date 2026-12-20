import { Alerta } from '@/components/ui/Alerta';
import { Valor } from '@/components/ui/Valor';
import type { Previsto } from '@/features/recorrencia/api/previstos';
import { useDesfazerPulo, usePularPrevisto } from '@/features/recorrencia/hooks/usePrevistos';
import {
  acoesDaSituacao,
  referenteA,
  rotuloSituacao,
  textoConfirmar,
} from '@/features/recorrencia/lib/previstos';
import { mensagemErro } from '@/lib/errosApi';
import { ESTILO_LINK_BOTAO, LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';
import { formatarData } from '@/lib/formatadores';

const ESTILO_SITUACAO: Record<Previsto['situacao'], string> = {
  PREVISTO: 'bg-fundo text-texto-suave',
  A_CONFIRMAR: 'bg-marca/10 text-marca',
  ATRASADO: 'bg-erro-fundo text-erro',
  CONFIRMADO: 'bg-sucesso-fundo text-sucesso',
  PULADO: 'bg-fundo text-texto-suave line-through',
};

type Props = {
  previsto: Previsto;
  aoConfirmar: (previsto: Previsto) => void;
  aoAjustarData: (previsto: Previsto) => void;
};

export function LinhaPrevisto({ previsto, aoConfirmar, aoAjustarData }: Props) {
  // Cada linha com a sua: só ela fica desativada enquanto pula ou desfaz
  const pular = usePularPrevisto();
  const desfazer = useDesfazerPulo();
  const acoes = acoesDaSituacao(previsto.situacao);
  const referente = referenteA(previsto);
  const erro = pular.error ?? desfazer.error;

  return (
    <li className="space-y-3 p-4">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0 space-y-1">
          <p className="font-medium">
            {previsto.nome}
            {referente && (
              <span className="ml-2 text-sm font-normal text-texto-suave">{referente}</span>
            )}
          </p>
          <p className="text-sm text-texto-suave">
            {formatarData(previsto.data)} · {(previsto.conta ?? previsto.cartao)?.nome} ·{' '}
            {previsto.categoria?.nome ?? 'Sem categoria'}
          </p>
        </div>
        <div className="flex shrink-0 flex-col items-end gap-1">
          <Valor valor={previsto.valor} className="font-semibold" />
          <span
            className={`rounded-full px-2 py-0.5 text-xs font-semibold ${ESTILO_SITUACAO[previsto.situacao]}`}
          >
            {rotuloSituacao(previsto)}
          </span>
        </div>
      </div>

      {acoes === 'pendente' && (
        <div className="flex flex-wrap gap-2">
          {/* O diálogo só conhece conta: no cartão, criaria uma despesa em vez de uma compra */}
          {!previsto.cartao && (
            <button type="button" className={LINK_PRIMARIO} onClick={() => aoConfirmar(previsto)}>
              {textoConfirmar(previsto.tipo)}
            </button>
          )}
          <button
            type="button"
            className={LINK_SECUNDARIO}
            disabled={pular.isPending}
            onClick={() => pular.mutate(previsto)}
          >
            {pular.isPending ? 'Pulando…' : 'Pular'}
          </button>
          <button
            type="button"
            className={`${ESTILO_LINK_BOTAO} text-texto-suave hover:bg-fundo hover:text-texto`}
            onClick={() => aoAjustarData(previsto)}
          >
            Ajustar data
          </button>
        </div>
      )}
      {acoes === 'pulado' && (
        <button
          type="button"
          className={LINK_SECUNDARIO}
          disabled={desfazer.isPending}
          onClick={() => desfazer.mutate(previsto)}
        >
          {desfazer.isPending ? 'Desfazendo…' : 'Desfazer'}
        </button>
      )}
      {erro && <Alerta tipo="erro">{mensagemErro(erro)}</Alerta>}
    </li>
  );
}
