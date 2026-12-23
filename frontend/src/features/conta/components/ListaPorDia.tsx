import { useId, type ReactNode } from 'react';
import { Card } from '@/components/ui/Card';
import { agruparPorDia, tituloDoDia } from '@/features/conta/lib/agruparPorDia';
import { hojeEmSaoPaulo } from '@/lib/datas';

type Props<T> = {
  itens: T[];
  dataDe: (item: T) => string;
  /** Uma linha, com a `key`. */
  children: (item: T) => ReactNode;
};

/** Um card por dia, com a data no título. Os itens já chegam em ordem. */
export function ListaPorDia<T>({ itens, dataDe, children }: Props<T>) {
  const id = useId();
  const hoje = hojeEmSaoPaulo();
  return agruparPorDia(itens, dataDe).map(({ data, itens: doDia }) => (
    <div key={data} className="space-y-2">
      <h3 id={`${id}-${data}`} className="text-sm font-semibold text-texto-suave">
        {tituloDoDia(data, hoje)}
      </h3>
      <Card como="ul" aria-labelledby={`${id}-${data}`} className="divide-y divide-borda">
        {doDia.map(children)}
      </Card>
    </div>
  ));
}
