import type { ReactNode } from 'react';
import type { Conta } from '@/api/contas';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import type { Recorrencia } from '@/features/recorrencia/api/recorrencias';
import { useRecorrencias } from '@/features/recorrencia/hooks/useRecorrencias';
import { useContas } from '@/hooks/useContas';
import { mensagemErro } from '@/lib/errosApi';

/**
 * Busca a recorrência da URL na lista das ativas (a API não tem GET de uma recorrência só; a encerrada não
 * se edita) e as contas ativas, opções do formulário. Trata carregando, erro e recorrência inexistente.
 */
export function ComRecorrencia({
  recorrenciaId,
  children,
}: {
  recorrenciaId: string;
  children: (recorrencia: Recorrencia, contas: Conta[]) => ReactNode;
}) {
  const recorrencias = useRecorrencias();
  const contas = useContas();

  const comErro = recorrencias.isError ? recorrencias : contas.isError ? contas : null;
  if (comErro) {
    return (
      <ErroAoCarregar
        mensagem={`Não foi possível carregar a recorrência: ${mensagemErro(comErro.error)}`}
        aoTentarDeNovo={() => {
          if (recorrencias.isError) recorrencias.refetch();
          if (contas.isError) contas.refetch();
        }}
      />
    );
  }
  if (!recorrencias.isSuccess || !contas.isSuccess) {
    return <Carregando texto="Carregando recorrência…" />;
  }

  const recorrencia = recorrencias.data.find((r) => r.id === recorrenciaId);
  if (recorrencia) return children(recorrencia, contas.data);

  return (
    <Vazio>
      <p>Recorrência não encontrada. Ela pode ter sido encerrada ou excluída.</p>
      <LinkTexto to="/recorrencias" className="mt-2 inline-block">
        Ver minhas recorrências
      </LinkTexto>
    </Vazio>
  );
}
