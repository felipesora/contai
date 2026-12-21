import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { Valor } from '@/components/ui/Valor';
import { Vazio } from '@/components/ui/Vazio';
import { Grafico } from '@/features/painel/components/Grafico';
import { useMesesDoAno } from '@/features/painel/hooks/usePainel';
import { barrasDoMes, FUNDO_DA_SERIE, NOME_DA_SERIE } from '@/features/painel/lib/graficos';
import { useMes } from '@/hooks/useMes';
import { mensagemErro } from '@/lib/errosApi';
import { formatarMes, type Mes } from '@/lib/mes';

/** Receitas, despesas e investimentos do mês do topo, lado a lado e na mesma escala, a partir de zero. */
export function BarrasDoMes() {
  const { mes } = useMes();
  const meses = useMesesDoAno(Number(mes.slice(0, 4)));

  return (
    <Grafico
      id="titulo-barras-do-mes"
      titulo="O mês"
      nota="Só o que entrou, saiu e foi investido neste mês, até hoje"
    >
      {meses.isPending ? (
        <Carregando texto="Carregando o mês…" />
      ) : meses.isError ? (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar o mês: ${mensagemErro(meses.error)}`}
          aoTentarDeNovo={() => meses.refetch()}
        />
      ) : (
        <Barras resultado={barrasDoMes(meses.data.find((item) => item.mes === mes))} mes={mes} />
      )}
    </Grafico>
  );
}

function Barras({ resultado, mes }: { resultado: ReturnType<typeof barrasDoMes>; mes: Mes }) {
  if (resultado.estado === 'futuro') return <Vazio>Este mês ainda não começou.</Vazio>;
  if (resultado.estado === 'vazio') {
    return <Vazio>Nenhuma receita, despesa ou investimento em {formatarMes(mes)}.</Vazio>;
  }
  return (
    <>
      {/* O pt-6 guarda lugar para o valor em cima da barra mais alta */}
      <div aria-hidden="true" className="flex h-48 gap-3 border-b border-borda pt-6 sm:gap-6">
        {resultado.barras.map(({ serie, valor, fracao }) => (
          <div key={serie} className="flex h-full min-w-0 flex-1 items-end justify-center">
            <div
              className={`relative w-full max-w-20 rounded-t ${FUNDO_DA_SERIE[serie]}`}
              style={{ height: `${fracao * 100}%` }}
            >
              <span className="absolute bottom-full left-1/2 mb-1 -translate-x-1/2 text-xs font-semibold whitespace-nowrap tabular-nums sm:text-sm">
                <Valor valor={valor} neutro />
              </span>
            </div>
          </div>
        ))}
      </div>
      <div aria-hidden="true" className="flex gap-3 sm:gap-6">
        {resultado.barras.map(({ serie }) => (
          <span key={serie} className="min-w-0 flex-1 text-center text-sm text-texto-suave">
            {NOME_DA_SERIE[serie]}
          </span>
        ))}
      </div>
      <table className="sr-only">
        <caption>Receitas, despesas e investimentos de {formatarMes(mes)}</caption>
        <tbody>
          {resultado.barras.map(({ serie, valor }) => (
            <tr key={serie}>
              <th scope="row">{NOME_DA_SERIE[serie]}</th>
              <td>
                <Valor valor={valor} neutro />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </>
  );
}
