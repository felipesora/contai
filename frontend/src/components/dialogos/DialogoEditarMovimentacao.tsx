import { DialogoMovimentacao } from '@/components/form/DialogoMovimentacao';
import { useAviso } from '@/hooks/useAviso';
import { useEditarMovimentacao } from '@/hooks/useMovimentacoes';
import type { ValorApi } from '@/lib/dinheiro';
import { mensagemErro } from '@/lib/errosApi';
import { limparErro } from '@/lib/limparErro';

export type Movimentacao = {
  tipo: 'APLICACAO' | 'RESGATE';
  transferenciaId: string;
  valor: ValorApi;
  data: string;
  descricao: string | null;
  conta: { id: string; nome: string } | null;
  /** A resposta de "já estava no saldo?" da conta. Nula se não envolve uma conta comum. */
  incluidoNoSaldoDaConta: boolean | null;
  nomeDoProduto: string | null;
};

type Props = {
  produtoId: string;
  movimentacao: Movimentacao;
  /** Recebe a data salva. */
  aoConcluir: (data: string) => void;
  aoCancelar: () => void;
};

export function DialogoEditarMovimentacao({
  produtoId,
  movimentacao,
  aoConcluir,
  aoCancelar,
}: Props) {
  const avisar = useAviso();
  const editar = useEditarMovimentacao(produtoId, movimentacao.transferenciaId);
  const aplicacao = movimentacao.tipo === 'APLICACAO';
  return (
    <DialogoMovimentacao
      titulo={aplicacao ? 'Editar aplicação' : 'Editar resgate'}
      textoConfirmar="Salvar"
      ponta={aplicacao ? 'origem' : 'destino'}
      rotuloConta={aplicacao ? 'Saiu de' : 'Entrou em'}
      rotuloValor="Valor"
      gravada={movimentacao}
      confirmando={editar.isPending}
      erro={editar.isError ? mensagemErro(editar.error) : undefined}
      aoMudar={limparErro(editar)}
      aoConfirmar={({ valor, data, descricao = null, incluidoNoSaldoDaConta }) =>
        editar.mutate(
          { valor, data, descricao, incluidoNoSaldoDaConta },
          {
            onSuccess: () => {
              avisar(aplicacao ? 'Aplicação alterada.' : 'Resgate alterado.');
              aoConcluir(data);
            },
          },
        )
      }
      aoCancelar={aoCancelar}
    />
  );
}
