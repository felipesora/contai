import { useState } from 'react';
import { Link } from 'react-router-dom';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { IconeEditar, IconeEncerrar, IconeExcluir } from '@/components/ui/Icones';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import {
  DialogosDaRecorrencia,
  type Dialogo,
} from '@/features/recorrencia/components/DialogosDaRecorrencia';
import { LinhaRecorrencia } from '@/features/recorrencia/components/LinhaRecorrencia';
import { PrevistosDoMes } from '@/features/recorrencia/components/PrevistosDoMes';
import { SemConta } from '@/features/recorrencia/components/SemConta';
import { useRecorrencias } from '@/features/recorrencia/hooks/useRecorrencias';
import { useContas } from '@/hooks/useContas';
import { mensagemErro } from '@/lib/errosApi';
import { ACAO_DA_LINHA, LINK_PRIMARIO, LINK_SECUNDARIO } from '@/lib/estilos';

export function Recorrencias() {
  const recorrencias = useRecorrencias();
  const contas = useContas();
  const [dialogo, setDialogo] = useState<Dialogo | null>(null);

  // As contas só decidem qual vazio mostrar: com recorrências, o erro delas não atrapalha a lista
  const vazia = recorrencias.isSuccess && recorrencias.data.length === 0;
  const consultaComErro = recorrencias.isError
    ? recorrencias
    : vazia && contas.isError
      ? contas
      : null;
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

      {consultaComErro && (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar as recorrências: ${mensagemErro(consultaComErro.error)}`}
          aoTentarDeNovo={() => consultaComErro.refetch()}
        />
      )}

      {carregando && <Carregando texto="Carregando recorrências…" />}

      {vazia && contas.isSuccess && contas.data.length === 0 && <SemConta />}
      {vazia && contas.isSuccess && contas.data.length > 0 && (
        <Vazio>
          <p>Você ainda não tem recorrências.</p>
          <LinkTexto to="/recorrencias/nova" className="mt-2 inline-block">
            Criar a primeira recorrência
          </LinkTexto>
        </Vazio>
      )}

      {recorrencias.isSuccess && recorrencias.data.length > 0 && (
        <div className="space-y-3">
          <h2 className="text-lg font-semibold">Cadastradas</h2>
          <ul
            aria-label="Recorrências"
            className="divide-y divide-borda rounded-2xl border border-borda bg-superficie"
          >
            {recorrencias.data.map((recorrencia) => (
              <LinhaRecorrencia
                key={recorrencia.id}
                recorrencia={recorrencia}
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
                      onClick={() => setDialogo({ acao: 'encerrar', recorrencia })}
                    >
                      <IconeEncerrar />
                    </button>
                    <button
                      type="button"
                      aria-label={`Excluir ${recorrencia.nome}`}
                      className={`${ACAO_DA_LINHA} hover:text-erro`}
                      onClick={() => setDialogo({ acao: 'excluir', recorrencia })}
                    >
                      <IconeExcluir />
                    </button>
                  </>
                }
              />
            ))}
          </ul>
        </div>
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
