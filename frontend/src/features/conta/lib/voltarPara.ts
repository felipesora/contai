/**
 * Para onde voltar depois de editar um lançamento. Quem abre a edição passa uma chave pelo `state` do
 * `Link` do React Router, e não um endereço pela URL: um `?voltar=` na URL deixaria montar um link que,
 * depois de salvar, leva para outro site. Aqui só uma chave conhecida vira caminho; qualquer outra coisa
 * cai no padrão, o extrato da conta.
 */
const DESTINOS = { lancamentos: '/lancamentos' } as const;

export type Origem = keyof typeof DESTINOS;

export type EstadoDeVolta = { voltarPara: Origem };

export function estadoDeVolta(origem: Origem): EstadoDeVolta {
  return { voltarPara: origem };
}

/** `estado` é o `location.state`, que pode ser qualquer coisa. */
export function destinoDeVolta(estado: unknown, padrao: string): string {
  if (typeof estado !== 'object' || estado === null || !('voltarPara' in estado)) return padrao;
  const origem = estado.voltarPara;
  return typeof origem === 'string' && Object.hasOwn(DESTINOS, origem)
    ? DESTINOS[origem as Origem]
    : padrao;
}
