import { Fragment, type ReactNode } from 'react';
import { Valor } from '@/components/ui/Valor';
import type { OpcaoDePagamento } from '@/features/painel/api/possoComprar';
import { Bloco } from '@/features/painel/components/Bloco';
import {
  destaqueDaConta,
  formaDePagar,
  rotuloDaCompra,
  rotuloDaSobra,
  rotuloDoQueFalta,
} from '@/features/painel/lib/textosPossoComprar';
import { paraCentavos, type ValorApi } from '@/lib/dinheiro';

type Props = {
  opcao: OpcaoDePagamento;
  saldoAtual: ValorApi;
  hoje: string;
};

/**
 * De onde sai o quanto sobra, como num extrato. Já foi um gráfico, e as pessoas não entenderam os meses; e já parou só no
 * dia mais apertado, e de 2x em diante todas as opções davam o mesmo valor.
 */
export function ContaDaCompra({ opcao, saldoAtual, hoje }: Props) {
  const { conta } = opcao;
  const destaque = destaqueDaConta(opcao, hoje);
  return (
    <Bloco id="titulo-conta" titulo="Se você comprar hoje" nota={`Pagando ${formaDePagar(opcao)}`}>
      <dl className="text-sm">
        <Linha rotulo="Você tem hoje">
          <Valor valor={saldoAtual} />
        </Linha>
        {conta.etapas.map((etapa, indice) => {
          const compra = rotuloDaCompra(opcao, indice, hoje);
          return (
            <Fragment key={etapa.ate}>
              <Parte rotulo="Vai receber" sinal="mais" valor={etapa.receitas} />
              <Parte rotulo="Contas a pagar" sinal="menos" valor={etapa.despesas} />
              <Parte rotulo="Faturas que já existem" sinal="menos" valor={etapa.faturas} />
              {etapa.gastoDoDiaADia !== null && (
                <Parte
                  rotulo="Seus gastos do dia a dia"
                  sinal="menos"
                  valor={etapa.gastoDoDiaADia}
                />
              )}
              {compra && <Parte rotulo={compra} sinal="menos" valor={etapa.compra} comZero />}
              <Linha rotulo={rotuloDaSobra(etapa, hoje)} total>
                <Valor valor={etapa.sobra} />
              </Linha>
            </Fragment>
          );
        })}
        {conta.parcelasAPagar > 0 && (
          <Linha rotulo={rotuloDoQueFalta(conta)}>
            <Valor valor={conta.faltaPagar} />
          </Linha>
        )}
      </dl>
      <div className="rounded-campo border border-borda bg-fundo p-3">
        <p className="text-sm text-texto-suave">No período mais apertado</p>
        <p className="text-lg font-bold">{destaque.titulo}</p>
        <p className="text-sm text-texto-suave">{destaque.texto}</p>
      </div>
    </Bloco>
  );
}

const SINAL = { mais: '+', menos: '−' } as const;

/** O que entra ou sai. Zerada, não aparece, a não ser com `comZero`. */
function Parte({
  rotulo,
  sinal,
  valor,
  comZero = false,
}: {
  rotulo: string;
  sinal: keyof typeof SINAL;
  valor: ValorApi;
  comZero?: boolean;
}) {
  const zero = paraCentavos(valor) === 0n;
  if (zero && !comZero) return null;
  return (
    <Linha rotulo={rotulo}>
      {!zero && (
        <>
          {/* Por extenso para o leitor de tela: muitos pulam o "−" */}
          <span aria-hidden="true">{SINAL[sinal]} </span>
          <span className="sr-only">{sinal} </span>
        </>
      )}
      <Valor valor={valor} />
    </Linha>
  );
}

function Linha({
  rotulo,
  total = false,
  children,
}: {
  rotulo: string;
  total?: boolean;
  children: ReactNode;
}) {
  return (
    <div
      className={`flex justify-between gap-4 py-2 ${total ? 'mt-1 mb-3 border-t border-borda pt-3 font-bold' : ''}`}
    >
      <dt className={total ? '' : 'text-texto-suave'}>{rotulo}</dt>
      <dd className={`text-right whitespace-nowrap ${total ? '' : 'font-semibold'}`}>{children}</dd>
    </div>
  );
}
