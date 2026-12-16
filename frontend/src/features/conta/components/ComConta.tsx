import type { ReactNode } from 'react';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import type { Conta } from '@/features/conta/api/contas';
import { useContas } from '@/features/conta/hooks/useContas';
import { mensagemErro } from '@/lib/errosApi';

type Props = {
  contaId: string;
  children: (conta: Conta, contas: Conta[]) => ReactNode;
};

/**
 * Busca a conta da URL na lista de contas ativas (a API não tem GET de uma conta só) e trata os
 * estados de carregando, erro e conta inexistente antes de mostrar a tela.
 */
export function ComConta({ contaId, children }: Props) {
  const contas = useContas();

  if (contas.isPending) return <Carregando texto="Carregando conta…" />;
  if (contas.isError) {
    return (
      <ErroAoCarregar
        mensagem={`Não foi possível carregar a conta: ${mensagemErro(contas.error)}`}
        aoTentarDeNovo={() => contas.refetch()}
      />
    );
  }

  const conta = contas.data.find((c) => c.id === contaId);
  if (!conta) {
    return (
      <Vazio>
        <p>Conta não encontrada. Ela pode ter sido arquivada.</p>
        <LinkTexto to="/contas" className="mt-2 inline-block">
          Ver minhas contas
        </LinkTexto>
      </Vazio>
    );
  }
  return children(conta, contas.data);
}
