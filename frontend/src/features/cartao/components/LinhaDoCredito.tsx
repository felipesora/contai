import { BlocoDeIcone } from '@/components/ui/BlocoDeIcone';
import { LinhaDeLista } from '@/components/ui/LinhaDeLista';
import { Valor } from '@/components/ui/Valor';
import type { ValorApi } from '@/lib/dinheiro';
import { formatarMes, somarMeses, type Mes } from '@/lib/mes';

/** O que sobrou da fatura anterior. É calculado, e não uma compra: não tem data, categoria nem ações (ADR 0027). */
export function LinhaDoCredito({ mes, credito }: { mes: Mes; credito: ValorApi }) {
  return (
    <LinhaDeLista
      icone={<BlocoDeIcone d="M5 12h14M13 6l6 6-6 6" cor="bg-cat-neutra" />}
      titulo={`Crédito da fatura de ${formatarMes(somarMeses(mes, -1))}`}
      detalhe="Abatido do total desta fatura"
      valor={<Valor valor={credito} tom="receita" comSinal />}
    />
  );
}
