import { useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { DialogoConfirmar } from '@/components/dialogos/DialogoConfirmar';
import { DialogoConfirmarNoCartao } from '@/components/dialogos/DialogoConfirmarNoCartao';
import { Alerta } from '@/components/ui/Alerta';
import { Card } from '@/components/ui/Card';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { SkeletonDeLista } from '@/components/ui/Skeleton';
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
import { useAviso } from '@/hooks/useAviso';
import { useDialogoDaLista } from '@/hooks/useDialogoDaLista';
import { useMes } from '@/hooks/useMes';
import { CHAVES } from '@/lib/chavesConsulta';
import { textoConfirmado } from '@/lib/confirmarPrevisto';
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
  const avisar = useAviso();
  const { dialogo, abrir, fechar, concluir, tituloDaLista } = useDialogoDaLista<Dialogo>();
  const [aviso, setAviso] = useState<Aviso | null>(null);

  /**
   * Chamado depois que os previstos já recarregaram. Se a linha saiu da tela (a data foi para outro mês),
   * diz para onde ela foi, para não parecer que sumiu. Devolve se disse.
   */
  const mostrarParaOndeFoi = (previsto: Previsto, textoSeSumiu: string) => {
    const atuais = queryClient.getQueryData<Previstos>(CHAVES.previstos(mes));
    const sumiu = !estaNaLista(atuais, chaveDoPrevisto(previsto));
    setAviso(sumiu ? { mes, texto: textoSeSumiu } : null);
    return sumiu;
  };

  if (previstos.isPending) return <SkeletonDeLista texto="Carregando previstos…" linhas={2} />;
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
        aoConfirmar={(p) => abrir({ acao: 'confirmar', previsto: p })}
        aoAjustarData={(p) => abrir({ acao: 'ajustar', previsto: p })}
        aoTrocarBotoes={() => tituloDaLista.current?.focus()}
      />
    ));

  return (
    <div className="space-y-6">
      {aviso?.mes === mes && <Alerta tipo="sucesso">{aviso.texto}</Alerta>}

      {atrasados.length > 0 && (
        <div className="space-y-3">
          <h2 className="text-lg font-semibold">Atrasados</h2>
          <Card como="ul" aria-label="Atrasados" className="divide-y divide-borda border-erro/30">
            {linhas(atrasados)}
          </Card>
        </div>
      )}

      <div className="space-y-3">
        <h2
          ref={tituloDaLista}
          tabIndex={-1}
          className="text-lg font-semibold first-letter:uppercase"
        >
          Previstos de {formatarMes(mes)}
        </h2>
        {doMes.length === 0 ? (
          <Vazio>Nada previsto em {formatarMes(mes)}.</Vazio>
        ) : (
          <Card
            como="ul"
            aria-label={`Previstos de ${formatarMes(mes)}`}
            className="divide-y divide-borda"
          >
            {linhas(doMes)}
          </Card>
        )}
      </div>

      {DialogoDeConfirmar && dialogo && (
        <DialogoDeConfirmar
          key={chaveDoPrevisto(dialogo.previsto)}
          previsto={dialogo.previsto}
          dataSugerida={dataSugeridaParaConfirmar(dialogo.previsto)}
          aoCancelar={fechar}
          aoConcluir={(data) => {
            const disse = mostrarParaOndeFoi(
              dialogo.previsto,
              `${dialogo.previsto.nome} foi confirmado em ${formatarData(data)} e aparece em ${formatarMes(mesDaData(data))}.`,
            );
            if (!disse) avisar(textoConfirmado(dialogo.previsto));
            concluir();
          }}
        />
      )}
      {dialogo?.acao === 'ajustar' && (
        <DialogoAjustarData
          key={chaveDoPrevisto(dialogo.previsto)}
          previsto={dialogo.previsto}
          aoCancelar={fechar}
          aoConcluir={(data) => {
            mostrarParaOndeFoi(
              dialogo.previsto,
              data
                ? `${dialogo.previsto.nome} agora cai em ${formatarData(data)}, em ${formatarMes(mesDaData(data))}.`
                : `${dialogo.previsto.nome} voltou para a data da regra, que cai em outro mês.`,
            );
            // A data nova pode levar a linha para fora da tela ou de "Atrasados" para o mês
            concluir();
          }}
        />
      )}
    </div>
  );
}
