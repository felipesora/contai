import { Valor } from '@/components/ui/Valor';
import type { OpcaoDePagamento } from '@/features/painel/api/possoComprar';
import { Bloco } from '@/features/painel/components/Bloco';
import { barrasDoMenorSaldo, type BarraDoMenorSaldo } from '@/features/painel/lib/menorSaldoPorMes';
import { formaDePagar } from '@/features/painel/lib/textosPossoComprar';
import { useValoresOcultos } from '@/hooks/useValoresOcultos';
import { formatarMoedaSemCentavos } from '@/lib/formatadores';
import { formatarMes, nomeDoMesDe } from '@/lib/mes';

type Props = {
  opcao: OpcaoDePagamento;
  temOutras: boolean;
  /** Se o gasto do dia a dia já foi descontado da projeção. */
  comGasto: boolean;
};

/** Uma barra por mês, e não uma linha: quem não tem costume com gráficos não entendeu a primeira versão. */
export function MenorSaldoPorMes({ opcao, temOutras, comGasto }: Props) {
  const ocultos = useValoresOcultos();
  const barras = barrasDoMenorSaldo(opcao);
  return (
    <Bloco
      id="titulo-menor-saldo"
      titulo="Menor saldo de cada mês"
      nota={`Se você pagar ${formaDePagar(opcao)}.${temOutras ? ' Toque em outra forma de pagar para comparar.' : ''}`}
    >
      <div
        aria-hidden="true"
        className="grid grid-cols-[auto_minmax(0,1fr)_auto] items-center gap-x-2.5 gap-y-3 text-sm"
      >
        {barras.map((barra) => (
          <div key={barra.mes} className="contents">
            <div>
              <p className="first-letter:uppercase">{nomeDoMesDe(barra.mes)}</p>
              <p className="text-[0.8125rem] text-texto-suave">dia {barra.dia}</p>
            </div>
            <div
              className={`h-6.5 min-w-[3px] rounded-md ${corDaBarra(barra, ocultos)}`}
              style={{ width: `${barra.fracao * 100}%` }}
            />
            <p
              className={`text-right tabular-nums ${barra.menor ? 'font-bold' : 'font-semibold'} ${
                barra.negativo && !ocultos ? 'text-erro' : ''
              }`}
            >
              {formatarMoedaSemCentavos(barra.valor)}
            </p>
          </div>
        ))}
      </div>
      {/* O sr-only vai na div: numa tabela ele não limita a largura, e o celular ganhava rolagem lateral */}
      <div className="sr-only">
        <table>
          <caption>Menor saldo de cada mês, pagando {formaDePagar(opcao)}</caption>
          <thead>
            <tr>
              <th scope="col">Mês</th>
              <th scope="col">Dia</th>
              <th scope="col">Menor saldo</th>
            </tr>
          </thead>
          <tbody>
            {barras.map(({ mes, dia, valor, menor }) => (
              <tr key={mes}>
                <th scope="row">{formatarMes(mes)}</th>
                <td>{dia}</td>
                <td>
                  <Valor valor={valor} />
                  {menor && ', o menor de todos'}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <p className="text-sm text-texto-suave">
        Cada barra é o dia do mês em que a conta fica com menos dinheiro, quase sempre a véspera do
        salário.{' '}
        {comGasto
          ? 'Os gastos do dia a dia já estão descontados.'
          : 'Ainda sem descontar os gastos do dia a dia, que não conheço.'}
      </p>
    </Bloco>
  );
}

/** Com os valores ocultos, sem o vermelho: como no `Valor`, a cor contaria que a conta fica negativa. */
function corDaBarra({ negativo, menor }: BarraDoMenorSaldo, ocultos: boolean): string {
  if (negativo && !ocultos) return 'bg-erro';
  return menor ? 'bg-destaque' : 'bg-botao';
}
