import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { Valor } from '@/components/ui/Valor';
import { Vazio } from '@/components/ui/Vazio';
import { Bloco } from '@/features/painel/components/Bloco';
import { AreaCarregando, EsqueletoDeBarras } from '@/features/painel/components/Esqueletos';
import { useMesesDoAno } from '@/features/painel/hooks/usePainel';
import { barrasDoMes, FUNDO_DA_SERIE, NOME_DA_SERIE } from '@/features/painel/lib/graficos';
import { useMes } from '@/hooks/useMes';
import { mensagemErro } from '@/lib/errosApi';
import { formatarMes, type Mes } from '@/lib/mes';

/** Receitas, despesas e investimentos do mês do topo, em barras deitadas e na mesma escala, a partir de zero. */
export function BarrasDoMes() {
  const { mes } = useMes();
  const meses = useMesesDoAno(Number(mes.slice(0, 4)));

  return (
    <Bloco
      id="titulo-barras-do-mes"
      titulo="O mês"
      nota="Só o que entrou, saiu e foi investido neste mês, até hoje"
    >
      {meses.isPending ? (
        <AreaCarregando texto="Carregando o mês…">
          <EsqueletoDeBarras />
        </AreaCarregando>
      ) : meses.isError ? (
        <ErroAoCarregar
          mensagem={`Não foi possível carregar o mês: ${mensagemErro(meses.error)}`}
          aoTentarDeNovo={() => meses.refetch()}
        />
      ) : (
        <Barras resultado={barrasDoMes(meses.data.find((item) => item.mes === mes))} mes={mes} />
      )}
    </Bloco>
  );
}

function Barras({ resultado, mes }: { resultado: ReturnType<typeof barrasDoMes>; mes: Mes }) {
  if (resultado.estado === 'futuro') return <Vazio>Este mês ainda não começou.</Vazio>;
  if (resultado.estado === 'vazio') {
    return <Vazio>Nenhuma receita, despesa ou investimento em {formatarMes(mes)}.</Vazio>;
  }
  return (
    <>
      <div aria-hidden="true" className="space-y-4">
        {resultado.barras.map(({ serie, valor, fracao }) => (
          <div key={serie}>
            <div className="flex flex-wrap justify-between gap-x-3">
              <span className="text-texto-suave">{NOME_DA_SERIE[serie]}</span>
              <Valor valor={valor} neutro className="font-semibold" />
            </div>
            <div className="mt-1.5 h-3 overflow-hidden rounded-full bg-trilho">
              <div
                className={`h-full rounded-full ${FUNDO_DA_SERIE[serie]}`}
                style={{ width: `${fracao * 100}%` }}
              />
            </div>
          </div>
        ))}
      </div>
      {/* O sr-only vai na div: numa tabela ele não limita a largura, e o celular ganhava rolagem lateral */}
      <div className="sr-only">
        <table>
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
      </div>
    </>
  );
}
