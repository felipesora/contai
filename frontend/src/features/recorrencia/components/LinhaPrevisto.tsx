import { Alerta } from '@/components/ui/Alerta';
import { IconeCategoria } from '@/components/ui/IconeCategoria';
import { LinhaDeLista } from '@/components/ui/LinhaDeLista';
import { Selo, type TomDoSelo } from '@/components/ui/Selo';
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

const TOM_DA_SITUACAO: Record<Previsto['situacao'], TomDoSelo> = {
  PREVISTO: 'neutro',
  A_CONFIRMAR: 'marca',
  ATRASADO: 'erro',
  CONFIRMADO: 'sucesso',
  PULADO: 'neutro',
};

const DICA_PULAR = 'Este mês não acontece. A recorrência continua nos próximos meses.';
const DICA_AJUSTAR_DATA = 'Muda a data só deste mês, sem mudar a recorrência.';

type Props = {
  previsto: Previsto;
  aoConfirmar: (previsto: Previsto) => void;
  aoAjustarData: (previsto: Previsto) => void;
  /** Pular troca os botões da linha por Desfazer, e desfazer traz os outros de volta: o que tinha o foco some. */
  aoTrocarBotoes: () => void;
};

export function LinhaPrevisto({ previsto, aoConfirmar, aoAjustarData, aoTrocarBotoes }: Props) {
  // Cada linha com a sua: só ela fica desativada enquanto pula ou desfaz
  const pular = usePularPrevisto();
  const desfazer = useDesfazerPulo();
  const acoes = acoesDaSituacao(previsto.situacao);
  const referente = referenteA(previsto);
  const erro = pular.error ?? desfazer.error;
  // No cartão, o atrasado só espera confirmação: o alerta é amarelo, não vermelho
  const tomSituacao =
    previsto.situacao === 'ATRASADO' && previsto.cartao
      ? 'alerta'
      : TOM_DA_SITUACAO[previsto.situacao];

  return (
    <LinhaDeLista
      icone={<IconeCategoria nome={previsto.categoria?.nome ?? null} />}
      titulo={
        <>
          {previsto.nome}{' '}
          {referente && (
            <span className="inline-block text-sm font-normal text-texto-suave">{referente}</span>
          )}
        </>
      }
      detalhe={
        <>
          {textoDaData(previsto)} · {(previsto.conta ?? previsto.cartao)?.nome} ·{' '}
          {previsto.categoria?.nome ?? 'Sem categoria'}
        </>
      }
      valor={
        <div className="flex flex-col items-end gap-1">
          <Valor valor={previsto.valor} tom={tomDoTipo(previsto.tipo)} comSinal />
          <Selo tom={tomSituacao} className={previsto.situacao === 'PULADO' ? 'line-through' : ''}>
            {rotuloSituacao(previsto)}
          </Selo>
        </div>
      }
      rodape={
        (acoes !== 'nenhuma' || erro) && (
          <div className="space-y-2">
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
                    onClick={() => pular.mutateAsync(previsto).then(aoTrocarBotoes, () => {})}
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
                onClick={() => desfazer.mutateAsync(previsto).then(aoTrocarBotoes, () => {})}
              >
                {desfazer.isPending ? 'Desfazendo…' : 'Desfazer'}
              </button>
            )}
            {erro && <Alerta tipo="erro">{mensagemErro(erro)}</Alerta>}
          </div>
        )
      }
    />
  );
}
