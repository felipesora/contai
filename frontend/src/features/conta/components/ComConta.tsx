import type { ReactNode } from 'react';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import type { Conta } from '@/api/contas';
import { useContas } from '@/hooks/useContas';
import { useContasArquivadas } from '@/features/conta/hooks/useContasEscrita';
import { mensagemErro } from '@/lib/errosApi';

type Props = {
  contaId: string;
  /** Procura também nas arquivadas. Só o extrato usa: as outras telas mudam a conta, e arquivada não muda. */
  incluirArquivadas?: boolean;
  /** `contas` são sempre as ativas: as opções de destino de uma transferência. */
  children: (conta: Conta, contas: Conta[]) => ReactNode;
};

/**
 * Busca a conta da URL na lista de contas (a API não tem GET de uma conta só) e trata os estados de
 * carregando, erro e conta inexistente antes de mostrar a tela.
 */
export function ComConta({ contaId, incluirArquivadas = false, children }: Props) {
  const contas = useContas();
  const ativa = contas.data?.find((c) => c.id === contaId);
  // A lista de arquivadas só é buscada quando a conta não está entre as ativas
  const procurarNasArquivadas = incluirArquivadas && contas.isSuccess && !ativa;
  const arquivadas = useContasArquivadas({ ativo: procurarNasArquivadas });

  const erro = (consulta: typeof contas) => (
    <ErroAoCarregar
      mensagem={`Não foi possível carregar a conta: ${mensagemErro(consulta.error)}`}
      aoTentarDeNovo={() => consulta.refetch()}
    />
  );

  if (contas.isPending) return <Carregando texto="Carregando conta…" />;
  if (contas.isError) return erro(contas);
  if (ativa) return children(ativa, contas.data);

  if (procurarNasArquivadas) {
    if (arquivadas.isPending) return <Carregando texto="Carregando conta…" />;
    if (arquivadas.isError) return erro(arquivadas);
    const arquivada = arquivadas.data.find((c) => c.id === contaId);
    if (arquivada) return children(arquivada, contas.data);
  }

  return (
    <Vazio>
      <p>
        {incluirArquivadas
          ? 'Conta não encontrada.'
          : 'Conta não encontrada. Ela pode ter sido arquivada.'}
      </p>
      <LinkTexto to="/contas" className="mt-2 inline-block">
        Ver minhas contas
      </LinkTexto>
    </Vazio>
  );
}
