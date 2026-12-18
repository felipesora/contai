import type { ReactNode } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Carregando } from '@/components/ui/Carregando';
import { ErroAoCarregar } from '@/components/ui/ErroAoCarregar';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';
import type { Conta } from '@/api/contas';
import type { Lancamento } from '@/features/conta/api/contas';
import { useExtrato } from '@/features/conta/hooks/useContasEscrita';
import { mensagemErro } from '@/lib/errosApi';
import type { Mes } from '@/lib/mes';

const FORMATO_MES = /^\d{4}-(0[1-9]|1[0-2])$/;

type Props = {
  conta: Conta;
  encontrar: (lancamento: Lancamento) => boolean;
  naoEncontrado: string;
  children: (lancamento: Lancamento) => ReactNode;
};

/**
 * Não existe GET de um lançamento só: o item é buscado no extrato do mês que vem na URL (`?mes=`).
 * Com o mês na URL, recarregar a página funciona.
 */
export function ComItemDoExtrato({ conta, encontrar, naoEncontrado, children }: Props) {
  const [parametros] = useSearchParams();
  const mesDaUrl = parametros.get('mes') ?? '';
  const mesValido = FORMATO_MES.test(mesDaUrl);
  // Com mês inválido a consulta não sai; a tela mostra "não encontrado"
  const extrato = useExtrato(conta.id, mesDaUrl as Mes, { ativo: mesValido });

  const naoAchou = (
    <Vazio>
      <p>{naoEncontrado}</p>
      <LinkTexto to={`/contas/${conta.id}`} className="mt-2 inline-block">
        Voltar ao extrato
      </LinkTexto>
    </Vazio>
  );

  if (!mesValido) return naoAchou;
  if (extrato.isPending) return <Carregando texto="Carregando…" />;
  if (extrato.isError) {
    return (
      <ErroAoCarregar
        mensagem={`Não foi possível carregar o extrato: ${mensagemErro(extrato.error)}`}
        aoTentarDeNovo={() => extrato.refetch()}
      />
    );
  }
  const item = extrato.data.find(encontrar);
  return item ? children(item) : naoAchou;
}
