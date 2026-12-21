import { useState } from 'react';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Card } from '@/components/ui/Card';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { IconeExcluir } from '@/components/ui/Icones';
import { Vazio } from '@/components/ui/Vazio';
import {
  DialogosDaRecorrencia,
  type Dialogo,
} from '@/features/recorrencia/components/DialogosDaRecorrencia';
import { LinhaRecorrencia } from '@/features/recorrencia/components/LinhaRecorrencia';
import { useRecorrenciasEncerradas } from '@/features/recorrencia/hooks/useRecorrencias';
import { mensagemErro } from '@/lib/errosApi';
import { ACAO_DA_LINHA } from '@/lib/estilos';
import { formatarMes } from '@/lib/mes';

export function RecorrenciasEncerradas() {
  const recorrencias = useRecorrenciasEncerradas();
  const [dialogo, setDialogo] = useState<Dialogo | null>(null);

  return (
    <section className="space-y-6">
      <CabecalhoTela
        comValores
        titulo="Recorrências encerradas"
        subtitulo="Não geram mais previstos. Os lançamentos já confirmados continuam."
        voltarPara="/recorrencias"
      />

      {recorrencias.isPending && <Carregando texto="Carregando recorrências encerradas…" />}

      {recorrencias.isError && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar as recorrências encerradas: ${mensagemErro(recorrencias.error)}`}
          aoTentarDeNovo={() => recorrencias.refetch()}
        />
      )}

      {recorrencias.isSuccess && recorrencias.data.length === 0 && (
        <Vazio>Você não tem recorrências encerradas.</Vazio>
      )}

      {recorrencias.isSuccess && recorrencias.data.length > 0 && (
        <Card como="ul" aria-label="Recorrências encerradas" className="divide-y divide-borda">
          {recorrencias.data.map((recorrencia) => (
            <LinhaRecorrencia
              key={recorrencia.id}
              recorrencia={recorrencia}
              detalhe={
                recorrencia.fim && (
                  <p className="text-sm text-texto-suave">
                    Último mês: {formatarMes(recorrencia.fim)}
                  </p>
                )
              }
              acoes={
                <button
                  type="button"
                  aria-label={`Excluir ${recorrencia.nome}`}
                  className={`${ACAO_DA_LINHA} hover:text-erro`}
                  onClick={() => setDialogo({ acao: 'excluir', recorrencia })}
                >
                  <IconeExcluir />
                </button>
              }
            />
          ))}
        </Card>
      )}

      {dialogo && (
        <DialogosDaRecorrencia
          key={dialogo.recorrencia.id}
          dialogo={dialogo}
          aoTrocar={setDialogo}
          aoFechar={() => setDialogo(null)}
        />
      )}
    </section>
  );
}
