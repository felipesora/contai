import { DialogoMovimentacao, type DadosDaPrevia } from '@/components/form/DialogoMovimentacao';
import { Valor } from '@/components/ui/Valor';
import { useAplicar } from '@/hooks/useMovimentacoes';
import { useAviso } from '@/hooks/useAviso';
import { negar, somar } from '@/lib/dinheiro';
import { mensagemErro } from '@/lib/errosApi';
import { limparErro } from '@/lib/limparErro';

type Props = {
  produto: { id: string; nome: string };
  aoConcluir: () => void;
  aoCancelar: () => void;
};

/** Tira o dinheiro de uma conta comum e põe no produto. */
export function DialogoAplicar({ produto, aoConcluir, aoCancelar }: Props) {
  const avisar = useAviso();
  const aplicar = useAplicar();
  return (
    <DialogoMovimentacao
      titulo={`Aplicar em ${produto.nome}`}
      textoConfirmar="Aplicar"
      ponta="origem"
      rotuloConta="De qual conta sai o dinheiro?"
      rotuloValor="Valor"
      previa={previaNaConta}
      confirmando={aplicar.isPending}
      erro={aplicar.isError ? mensagemErro(aplicar.error) : undefined}
      aoMudar={limparErro(aplicar)}
      aoConfirmar={(dados) =>
        aplicar.mutate(
          { produtoId: produto.id, ...dados },
          {
            onSuccess: () => {
              avisar('Aplicação registrada.');
              aoConcluir();
            },
          },
        )
      }
      aoCancelar={aoCancelar}
    />
  );
}

function previaNaConta({ conta, valor, mudaOSaldo }: DadosDaPrevia) {
  if (!conta) return null;
  if (!mudaOSaldo) return `O saldo da conta ${conta.nome} não muda. Não conta como despesa.`;
  return (
    <>
      {conta.nome}: <Valor valor={conta.saldoAtual} neutro /> →{' '}
      <Valor
        valor={somar([conta.saldoAtual, negar(valor)])}
        neutro
        className="font-semibold text-texto"
      />
      . Não conta como despesa.
    </>
  );
}
