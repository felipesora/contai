import { Card } from '@/components/ui/Card';
import { Selo } from '@/components/ui/Selo';
import type { RespostaDaCompra } from '@/features/painel/api/possoComprar';
import {
  nomeDaOpcao,
  pesoNaRenda,
  precoDaOpcao,
  saldoDaOpcao,
  seloDaOpcao,
} from '@/features/painel/lib/textosPossoComprar';
import { useValoresOcultos } from '@/hooks/useValoresOcultos';

type Props = {
  resposta: RespostaDaCompra;
  /** As parcelas da opção que o gráfico mostra. */
  selecionada: number;
  hoje: string;
  aoSelecionar: (parcelas: number) => void;
};

export function FormasDePagar({ resposta, selecionada, hoje, aoSelecionar }: Props) {
  const ocultos = useValoresOcultos();
  return (
    <Card como="section" aria-labelledby="titulo-formas" className="min-w-0 space-y-3 p-4 sm:p-5">
      <h2 id="titulo-formas" className="text-lg font-bold">
        Formas de pagar
      </h2>
      <ul aria-labelledby="titulo-formas" className="space-y-0.5">
        {resposta.opcoes.map((opcao) => {
          const ativa = opcao.parcelas === selecionada;
          const saldo = saldoDaOpcao(opcao, resposta.situacao, hoje);
          const peso = pesoNaRenda(opcao, ocultos);
          const selo = seloDaOpcao(opcao, resposta);
          return (
            <li key={opcao.parcelas}>
              <button
                type="button"
                aria-pressed={ativa}
                onClick={() => aoSelecionar(opcao.parcelas)}
                className={`grid min-h-14 w-full grid-cols-[minmax(0,1fr)_auto] items-center gap-x-3 gap-y-1 rounded-campo border px-3 py-2.5 text-left sm:grid-cols-[5rem_minmax(0,1fr)_auto] ${
                  ativa ? 'border-marca bg-fundo' : 'border-transparent hover:bg-trilho'
                }`}
              >
                <span className="font-bold">{nomeDaOpcao(opcao)}</span>
                {/* No celular vai para a linha de baixo: na coluna estreita, o "-" se separava do valor */}
                <span className="order-last col-span-2 text-sm tabular-nums sm:order-none sm:col-span-1">
                  <span className="block">{saldo.texto}</span>
                  {saldo.data && (
                    <span className="block text-[0.8125rem] text-texto-suave">{saldo.data}</span>
                  )}
                  <span className="block text-[0.8125rem] text-texto-suave">
                    {precoDaOpcao(opcao)}
                  </span>
                  {peso && <span className="block text-[0.8125rem] text-texto-suave">{peso}</span>}
                </span>
                <Selo tom={selo.tom} className="whitespace-nowrap">
                  {selo.texto}
                </Selo>
              </button>
            </li>
          );
        })}
      </ul>
    </Card>
  );
}
