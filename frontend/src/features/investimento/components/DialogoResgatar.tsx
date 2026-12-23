import { useState } from 'react';
import { DialogoMovimentacao, type DadosDaPrevia } from '@/components/form/DialogoMovimentacao';
import { Valor } from '@/components/ui/Valor';
import type { InvestimentoDetalhado } from '@/features/investimento/api/investimentos';
import { Rendimento } from '@/components/ui/Rendimento';
import { useResgatar } from '@/features/investimento/hooks/useInvestimentos';
import { previaDoResgate } from '@/features/investimento/lib/previas';
import { useAviso } from '@/hooks/useAviso';
import { mensagemErro } from '@/lib/errosApi';
import { limparErro } from '@/lib/limparErro';

type Props = { produto: InvestimentoDetalhado; aoFechar: () => void };

export function DialogoResgatar({ produto, aoFechar }: Props) {
  const avisar = useAviso();
  const resgatar = useResgatar(produto.id);
  const [total, setTotal] = useState(false);
  return (
    <DialogoMovimentacao
      titulo={`Resgatar de ${produto.nome}`}
      textoConfirmar="Resgatar"
      ponta="destino"
      rotuloConta="Em qual conta o dinheiro entra?"
      rotuloValor="Quanto caiu na conta?"
      opcaoExtra={
        <label className="flex min-h-11 cursor-pointer items-center gap-3 text-sm font-semibold">
          <input
            type="checkbox"
            checked={total}
            onChange={(evento) => setTotal(evento.target.checked)}
            className="size-5 shrink-0 accent-botao focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-marca"
          />
          Resgatei tudo
        </label>
      }
      previa={({ valor, data }: DadosDaPrevia) => {
        const previa = previaDoResgate(produto, { valor, data, total });
        switch (previa?.tipo) {
          case 'total':
            return (
              <>
                O produto fica zerado. Rendimento final:{' '}
                <span className="font-semibold">
                  <Rendimento
                    rendimento={previa.rendimentoFinal}
                    rendimentoPercentual={null}
                    semValor=""
                  />
                </span>
                .
              </>
            );
          case 'parcial':
            return (
              <>
                O produto passa a valer{' '}
                <Valor valor={previa.passaAValer} neutro className="font-semibold text-texto" />.
                {produto.rendimento !== null && ' O rendimento não muda.'}
              </>
            );
          case 'valorNaoMuda':
            return 'O valor atual não muda: ele foi informado depois desse resgate.';
        }
      }}
      confirmando={resgatar.isPending}
      erro={resgatar.isError ? mensagemErro(resgatar.error) : undefined}
      aoMudar={limparErro(resgatar)}
      aoConfirmar={(dados) =>
        resgatar.mutate(
          { ...dados, total },
          {
            onSuccess: () => {
              avisar(total ? 'Resgate total registrado.' : 'Resgate registrado.');
              aoFechar();
            },
          },
        )
      }
      aoCancelar={aoFechar}
    >
      Valor atual no ContAI: <Valor valor={produto.valorAtual} neutro className="font-semibold" />
    </DialogoMovimentacao>
  );
}
