import type { Conta } from '@/api/contas';

type Opcao = { valor: string; rotulo: string };

/**
 * Opções de conta: as ativas e, na edição, a atual mesmo arquivada. Sem ela, o select abriria em outra
 * conta, e salvar trocaria a conta sem a pessoa perceber. Na criação, com mais de uma conta, nenhuma vem
 * escolhida: a primeira opção pede a escolha.
 */
export function opcoesDeConta(
  ativas: Conta[],
  atual: { id: string; nome: string; arquivada: boolean } | null,
): Opcao[] {
  const opcoes = ativas.map((c) => ({ valor: c.id, rotulo: c.nome }));
  if (atual && !opcoes.some((o) => o.valor === atual.id)) {
    opcoes.unshift({
      valor: atual.id,
      rotulo: atual.arquivada ? `${atual.nome} (arquivada)` : atual.nome,
    });
  }
  const pedirEscolha = atual === null && ativas.length !== 1;
  return pedirEscolha ? [{ valor: '', rotulo: 'Escolha a conta' }, ...opcoes] : opcoes;
}
