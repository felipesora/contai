import { Link } from 'react-router-dom';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Card } from '@/components/ui/Card';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { IconeEditar, IconeEncerrar, IconeExcluir } from '@/components/ui/Icones';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Selo } from '@/components/ui/Selo';
import { SkeletonDeLista } from '@/components/ui/Skeleton';
import { Vazio } from '@/components/ui/Vazio';
import {
  DialogosDaRecorrencia,
  type Dialogo,
} from '@/features/recorrencia/components/DialogosDaRecorrencia';
import { LinhaRecorrencia } from '@/features/recorrencia/components/LinhaRecorrencia';
import { PrevistosDoMes } from '@/features/recorrencia/components/PrevistosDoMes';
import { ResumoMensal } from '@/features/recorrencia/components/ResumoMensal';
import { SemConta } from '@/features/recorrencia/components/SemConta';
import { useRecorrencias } from '@/features/recorrencia/hooks/useRecorrencias';
import { useContas } from '@/hooks/useContas';
import { useDialogoDaLista } from '@/hooks/useDialogoDaLista';
import { ehContaComum } from '@/lib/contaComum';
import { mensagemErro } from '@/lib/errosApi';
import { ACAO_DA_LINHA, LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';
import { formatarMes } from '@/lib/mes';

export function Recorrencias() {
  const recorrencias = useRecorrencias();
  const contas = useContas();
  const { dialogo, abrir, fechar, concluir, tituloDaLista } = useDialogoDaLista<Dialogo>();

  // As contas só decidem qual vazio mostrar: com recorrências, o erro delas não atrapalha a lista
  const vazia = recorrencias.isSuccess && recorrencias.data.length === 0;
  const consultaComErro = recorrencias.isError
    ? recorrencias
    : vazia && contas.isError
      ? contas
      : null;
  const semContaComum = contas.isSuccess && !contas.data.some(ehContaComum);
  const carregando = !consultaComErro && (recorrencias.isPending || (vazia && contas.isPending));

  return (
    <section className="space-y-6">
      <CabecalhoTela
        comMes
        titulo="Recorrências"
        subtitulo="Receitas e despesas que se repetem todo mês ou todo ano."
        acoes={
          <>
            <Link to="/recorrencias/nova" className={LINK_PRIMARIO}>
              Nova recorrência
            </Link>
            <Link to="/recorrencias/encerradas" className={LINK_SECUNDARIO}>
              Recorrências encerradas
            </Link>
          </>
        }
      />

      {/* O uso do dia a dia vem antes do cadastro */}
      <PrevistosDoMes ocultarSeVazio={!recorrencias.isSuccess || vazia} />

      {recorrencias.isSuccess && <ResumoMensal recorrencias={recorrencias.data} />}

      {consultaComErro && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar as recorrências: ${mensagemErro(consultaComErro.error)}`}
          aoTentarDeNovo={() => consultaComErro.refetch()}
        />
      )}

      {carregando && <SkeletonDeLista texto="Carregando recorrências…" />}

      {/* Também sem recorrências: é para onde vai o foco depois de excluir a última */}
      {recorrencias.isSuccess && (
        <h2
          ref={tituloDaLista}
          tabIndex={-1}
          className={vazia ? 'sr-only' : 'mb-3 text-lg font-semibold'}
        >
          Cadastradas
        </h2>
      )}
      {vazia && semContaComum && <SemConta soInvestimento={contas.data.length > 0} />}
      {vazia && contas.isSuccess && !semContaComum && (
        <Vazio>
          <p>Você ainda não tem recorrências.</p>
          <LinkTexto to="/recorrencias/nova" className="mt-2 inline-block">
            Criar a primeira recorrência
          </LinkTexto>
        </Vazio>
      )}

      {recorrencias.isSuccess && recorrencias.data.length > 0 && (
        <Card como="ul" aria-label="Recorrências" className="divide-y divide-borda">
          {recorrencias.data.map((recorrencia) => (
            <LinhaRecorrencia
              key={recorrencia.id}
              recorrencia={recorrencia}
              detalhe={
                recorrencia.fim &&
                !recorrencia.encerrada && (
                  <Selo tom="neutro" className="mt-1">
                    Termina em {formatarMes(recorrencia.fim)}
                  </Selo>
                )
              }
              acoes={
                <>
                  <Link
                    to={`/recorrencias/${recorrencia.id}/editar`}
                    aria-label={`Editar ${recorrencia.nome}`}
                    className={ACAO_DA_LINHA}
                  >
                    <IconeEditar />
                  </Link>
                  <button
                    type="button"
                    aria-label={`Encerrar ${recorrencia.nome}`}
                    className={ACAO_DA_LINHA}
                    onClick={() => abrir({ acao: 'encerrar', recorrencia })}
                  >
                    <IconeEncerrar />
                  </button>
                  <button
                    type="button"
                    aria-label={`Excluir ${recorrencia.nome}`}
                    className={`${ACAO_DA_LINHA} hover:text-erro`}
                    onClick={() => abrir({ acao: 'excluir', recorrencia })}
                  >
                    <IconeExcluir />
                  </button>
                </>
              }
            />
          ))}
        </Card>
      )}

      {dialogo && (
        <DialogosDaRecorrencia
          key={dialogo.recorrencia.id}
          dialogo={dialogo}
          aoTrocar={abrir}
          aoFechar={fechar}
          aoConcluir={concluir}
        />
      )}
    </section>
  );
}
