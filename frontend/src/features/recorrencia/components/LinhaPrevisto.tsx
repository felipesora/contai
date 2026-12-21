import { Alerta } from '@/components/ui/Alerta';
import { Valor } from '@/components/ui/Valor';
import type { Previsto } from '@/features/recorrencia/api/previstos';
import { useDesfazerPulo, usePularPrevisto } from '@/features/recorrencia/hooks/usePrevistos';
import {
  acoesDaSituacao,
  referenteA,
  rotuloSituacao,
  textoDaData,
} from '@/features/recorrencia/lib/previstos';
import { DICA_CONFIRMAR_NO_CARTAO, dicaConfirmar, textoConfirmar } from '@/lib/confirmarPrevisto';
import { mensagemErro } from '@/lib/errosApi';
import { tomDoTipo } from '@/lib/tomDoValor';
import { ESTILO_LINK_BOTAO, LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';

const ESTILO_SITUACAO: Record<Previsto['situacao'], string> = {
  PREVISTO: 'bg-fundo text-texto-suave',
  A_CONFIRMAR: 'bg-marca-fundo text-marca',
  ATRASADO: 'bg-erro-fundo text-erro',
  CONFIRMADO: 'bg-sucesso-fundo text-sucesso',
  PULADO: 'bg-fundo text-texto-suave line-through',
};

/** No cartão, o atrasado só espera confirmação: o alerta é amarelo, não vermelho. */
const ESTILO_AGUARDANDO = 'bg-alerta-fundo text-alerta';

const DICA_PULAR = 'Este mês não acontece. A recorrência continua nos próximos meses.';
const DICA_AJUSTAR_DATA = 'Muda a data só deste mês, sem mudar a recorrência.';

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
  const estiloSituacao =
    previsto.situacao === 'ATRASADO' && previsto.cartao
      ? ESTILO_AGUARDANDO
      : ESTILO_SITUACAO[previsto.situacao];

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
            {textoDaData(previsto)} · {(previsto.conta ?? previsto.cartao)?.nome} ·{' '}
            {previsto.categoria?.nome ?? 'Sem categoria'}
          </p>
        </div>
        <div className="flex shrink-0 flex-col items-end gap-1">
          <Valor
            valor={previsto.valor}
            tom={tomDoTipo(previsto.tipo)}
            comSinal
            className="font-semibold"
          />
          <span className={`rounded-full px-2 py-0.5 text-xs font-semibold ${estiloSituacao}`}>
            {rotuloSituacao(previsto)}
          </span>
        </div>
      </div>

      {acoes === 'pendente' && (
        <div className="space-y-2">
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              className={LINK_PRIMARIO}
              title={dicaConfirmar(previsto)}
              aria-description={dicaConfirmar(previsto)}
              onClick={() => aoConfirmar(previsto)}
            >
              {textoConfirmar(previsto)}
            </button>
            <button
              type="button"
              className={LINK_SECUNDARIO}
              title={DICA_PULAR}
              aria-description={DICA_PULAR}
              disabled={pular.isPending}
              onClick={() => pular.mutate(previsto)}
            >
              {pular.isPending ? 'Pulando…' : 'Pular'}
            </button>
            <button
              type="button"
              className={`${ESTILO_LINK_BOTAO} text-texto-suave hover:bg-fundo hover:text-texto`}
              title={DICA_AJUSTAR_DATA}
              aria-description={DICA_AJUSTAR_DATA}
              onClick={() => aoAjustarData(previsto)}
            >
              Ajustar data
            </button>
          </div>
          {/* Dica escrita, não só tooltip: no celular não há hover */}
          {previsto.cartao && (
            <p className="text-sm text-texto-suave">{DICA_CONFIRMAR_NO_CARTAO}</p>
          )}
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
