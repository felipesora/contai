import { Card } from '@/components/ui/Card';
import { IconeCategoria } from '@/components/ui/IconeCategoria';
import { Valor } from '@/components/ui/Valor';
import type { Recorrencia } from '@/features/recorrencia/api/recorrencias';
import { resumoMensal, type CategoriaDoResumo } from '@/features/recorrencia/lib/resumoMensal';
import { useValoresOcultos } from '@/hooks/useValoresOcultos';
import { mesAtual } from '@/lib/mes';

/**
 * Quanto a pessoa gasta por mês com o que se repete. Usa sempre o mês de hoje, e não o do seletor do topo, que vale só
 * para os previstos da mesma tela.
 */
export function ResumoMensal({ recorrencias }: { recorrencias: Recorrencia[] }) {
  const ocultos = useValoresOcultos();
  const resumo = resumoMensal(recorrencias, mesAtual());
  if (!resumo) return null;

  return (
    <Card como="section" aria-labelledby="titulo-resumo-mensal" className="space-y-4 p-4 sm:p-5">
      <div>
        <h2 id="titulo-resumo-mensal" className="text-lg font-semibold">
          Quanto você gasta por mês
        </h2>
        <p className="text-3xl font-bold">
          <Valor valor={resumo.total} neutro />
        </p>
        <p className="mt-1 text-sm text-texto-suave">
          Soma das despesas recorrentes de hoje. As anuais entram divididas por 12.
        </p>
      </div>
      <ul aria-label="Gasto por mês em cada categoria" className="space-y-4">
        {resumo.categorias.map((item) => (
          <Linha key={item.id} item={item} semBarra={ocultos} />
        ))}
      </ul>
    </Card>
  );
}

/** A barra é só para os olhos: nome, valor e quantidade estão escritos. */
function Linha({ item, semBarra }: { item: CategoriaDoResumo; semBarra: boolean }) {
  const { categoria, porMes, quantidade, larguraDaBarra } = item;
  return (
    <li className="flex items-start gap-3">
      <IconeCategoria nome={categoria} />
      <div className="min-w-0 flex-1 space-y-1.5">
        <div className="flex items-baseline justify-between gap-3 text-sm">
          <span className="min-w-0 font-medium break-words">{categoria ?? 'Sem categoria'}</span>
          <Valor valor={porMes} neutro className="shrink-0 font-semibold" />
        </div>
        {/* Com os valores ocultos, o tamanho da barra também contaria quanto a pessoa gasta */}
        <div aria-hidden="true" className="h-2 overflow-hidden rounded-full bg-trilho">
          {!semBarra && (
            <div
              className="h-full rounded-full bg-despesas"
              style={{ width: `${larguraDaBarra}%` }}
            />
          )}
        </div>
        <p className="text-sm text-texto-suave">
          {quantidade === 1 ? '1 recorrência' : `${quantidade} recorrências`}
        </p>
        {categoria === null && (
          <p className="text-sm text-texto-suave">
            Escolha uma categoria ao editar a recorrência para separar melhor.
          </p>
        )}
      </div>
    </li>
  );
}
