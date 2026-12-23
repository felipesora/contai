import { Valor } from '@/components/ui/Valor';
import type { TotalInvestido } from '@/features/investimento/api/investimentos';
import { useValoresOcultos } from '@/hooks/useValoresOcultos';
import { ehNegativo, paraCentavos, type ValorApi } from '@/lib/dinheiro';

type Props = Pick<TotalInvestido, 'rendimento' | 'rendimentoPercentual'> & {
  /** No lugar do rendimento, enquanto nenhum valor foi informado. */
  semValor: string;
};

/** "+R$ 96,10 (4,8%)": verde no ganho, vermelho na perda e sem cor no zero, sempre com o sinal escrito. */
export function Rendimento({ rendimento, rendimentoPercentual, semValor }: Props) {
  const ocultos = useValoresOcultos();
  if (rendimento === null) return <span className="text-sm font-normal">{semValor}</span>;
  if (ocultos) return <Valor valor={rendimento} />;
  return (
    <span className={corDoRendimento(rendimento)}>
      <Valor valor={rendimento} neutro comSinal />
      {rendimentoPercentual && (
        <span className="tabular-nums">{` (${rendimentoPercentual.replace('.', ',')}%)`}</span>
      )}
    </span>
  );
}

function corDoRendimento(rendimento: ValorApi) {
  if (paraCentavos(rendimento) === 0n) return '';
  return ehNegativo(rendimento) ? 'text-erro' : 'text-sucesso';
}
