import { useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { DialogoConfirmar } from '@/components/dialogos/DialogoConfirmar';
import { DialogoConfirmarNoCartao } from '@/components/dialogos/DialogoConfirmarNoCartao';
import { Alerta } from '@/components/ui/Alerta';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { Vazio } from '@/components/ui/Vazio';
import type { Previsto, Previstos } from '@/features/recorrencia/api/previstos';
import { DialogoAjustarData } from '@/features/recorrencia/components/DialogoAjustarData';
import { LinhaPrevisto } from '@/features/recorrencia/components/LinhaPrevisto';
import { usePrevistos } from '@/features/recorrencia/hooks/usePrevistos';
import {
  chaveDoPrevisto,
  dataSugeridaParaConfirmar,
  estaNaLista,
} from '@/features/recorrencia/lib/previstos';
import { useMes } from '@/hooks/useMes';
import { CHAVES } from '@/lib/chavesConsulta';
import { mesDaData } from '@/lib/datas';
import { mensagemErro } from '@/lib/errosApi';
import { formatarData } from '@/lib/formatadores';
import { formatarMes, type Mes } from '@/lib/mes';

type Dialogo = { acao: 'confirmar' | 'ajustar'; previsto: Previsto };

/** Só o aviso do mês em que foi dado: trocar de mês o esconde. */
type Aviso = { mes: Mes; texto: string };

/**
 * Atrasados de qualquer mês no topo e, depois, os itens do mês escolhido no cabeçalho. O previsto não
 * mexe no saldo: só o lançamento criado ao confirmar (ADR 0026). No cartão, confirmar cria uma compra, e o saldo muda
 * quando a fatura é paga (ADR 0027).
 *
 * `ocultarSeVazio`: sem recorrências ativas e sem nada previsto, a seção não aparece, e o convite de
 * criar a primeira recorrência fica sozinho na tela.
 */
export function PrevistosDoMes({ ocultarSeVazio = false }: { ocultarSeVazio?: boolean }) {
  const { mes } = useMes();
  const previstos = usePrevistos(mes);
  const queryClient = useQueryClient();
  const [dialogo, setDialogo] = useState<Dialogo | null>(null);
  const [aviso, setAviso] = useState<Aviso | null>(null);

  /**
   * Chamado depois que os previstos já recarregaram. Se a linha saiu da tela (a data foi para outro mês),
   * diz para onde ela foi, para não parecer que sumiu.
   */
  const concluir = (previsto: Previsto, textoSeSumiu: string) => {
    setDialogo(null);
    const atuais = queryClient.getQueryData<Previstos>(CHAVES.previstos(mes));
    setAviso(estaNaLista(atuais, chaveDoPrevisto(previsto)) ? null : { mes, texto: textoSeSumiu });
  };

  if (previstos.isPending) return <Carregando texto="Carregando previstos…" />;
  if (previstos.isError) {
    return (
      <ErroAoCarregar
        mensagem={`Não foi possível carregar os previstos: ${mensagemErro(previstos.error)}`}
        aoTentarDeNovo={() => previstos.refetch()}
      />
    );
  }

  const { atrasados, doMes } = previstos.data;
  const DialogoDeConfirmar =
    dialogo?.acao !== 'confirmar'
      ? null
      : dialogo.previsto.cartao
        ? DialogoConfirmarNoCartao
        : DialogoConfirmar;
  if (ocultarSeVazio && atrasados.length === 0 && doMes.length === 0) return null;

  const linhas = (lista: Previsto[]) =>
    lista.map((previsto) => (
      <LinhaPrevisto
        key={chaveDoPrevisto(previsto)}
        previsto={previsto}
        aoConfirmar={(p) => setDialogo({ acao: 'confirmar', previsto: p })}
        aoAjustarData={(p) => setDialogo({ acao: 'ajustar', previsto: p })}
      />
    ));

  return (
    <div className="space-y-6">
      {aviso?.mes === mes && <Alerta tipo="sucesso">{aviso.texto}</Alerta>}

      {atrasados.length > 0 && (
        <div className="space-y-3">
          <h2 className="text-lg font-semibold">Atrasados</h2>
          <ul
            aria-label="Atrasados"
            className="divide-y divide-borda rounded-2xl border border-erro/30 bg-superficie"
          >
            {linhas(atrasados)}
          </ul>
        </div>
      )}

      <div className="space-y-3">
        <h2 className="text-lg font-semibold first-letter:uppercase">
          Previstos de {formatarMes(mes)}
        </h2>
        {doMes.length === 0 ? (
          <Vazio>Nada previsto em {formatarMes(mes)}.</Vazio>
        ) : (
          <ul
            aria-label={`Previstos de ${formatarMes(mes)}`}
            className="divide-y divide-borda rounded-2xl border border-borda bg-superficie"
          >
            {linhas(doMes)}
          </ul>
        )}
      </div>

      {DialogoDeConfirmar && dialogo && (
        <DialogoDeConfirmar
          key={chaveDoPrevisto(dialogo.previsto)}
          previsto={dialogo.previsto}
          dataSugerida={dataSugeridaParaConfirmar(dialogo.previsto)}
          aoCancelar={() => setDialogo(null)}
          aoConcluir={(data) =>
            concluir(
              dialogo.previsto,
              `${dialogo.previsto.nome} foi confirmado em ${formatarData(data)} e aparece em ${formatarMes(mesDaData(data))}.`,
            )
          }
        />
      )}
      {dialogo?.acao === 'ajustar' && (
        <DialogoAjustarData
          key={chaveDoPrevisto(dialogo.previsto)}
          previsto={dialogo.previsto}
          aoCancelar={() => setDialogo(null)}
          aoConcluir={(data) =>
            concluir(
              dialogo.previsto,
              data
                ? `${dialogo.previsto.nome} agora cai em ${formatarData(data)}, em ${formatarMes(mesDaData(data))}.`
                : `${dialogo.previsto.nome} voltou para a data da regra, que cai em outro mês.`,
            )
          }
        />
      )}
    </div>
  );
}
