import { CHAVES_FILTRO } from '@/features/conta/lib/filtrosLancamentos';

/**
 * Para onde voltar depois de editar um lançamento. Quem abre a edição passa uma chave pelo `state` do
 * `Link` do React Router, e não um endereço pela URL: um `?voltar=` na URL deixaria montar um link que,
 * depois de salvar, leva para outro site. Aqui só uma chave conhecida vira caminho; qualquer outra coisa
 * cai no padrão, o extrato da conta.
 *
 * Os parâmetros da tela de origem (os filtros de Lançamentos) também voltam, mas só os conhecidos, e o
 * caminho é sempre o da chave: o texto recebido nunca vira o começo do endereço.
 */
const DESTINOS = {
  lancamentos: { caminho: '/lancamentos', parametros: CHAVES_FILTRO },
} as const;

export type Origem = keyof typeof DESTINOS;

export type EstadoDeVolta = { voltarPara: Origem; parametros?: string };

/** `parametros` é a query string da tela de origem, como `location.search` ou `URLSearchParams`. */
export function estadoDeVolta(origem: Origem, parametros?: string): EstadoDeVolta {
  return parametros ? { voltarPara: origem, parametros } : { voltarPara: origem };
}

/** `estado` é o `location.state`, que pode ser qualquer coisa. */
export function destinoDeVolta(estado: unknown, padrao: string): string {
  if (typeof estado !== 'object' || estado === null || !('voltarPara' in estado)) return padrao;
  const origem = estado.voltarPara;
  if (typeof origem !== 'string' || !Object.hasOwn(DESTINOS, origem)) return padrao;

  const destino = DESTINOS[origem as Origem];
  const recebidos = new URLSearchParams(
    'parametros' in estado && typeof estado.parametros === 'string' ? estado.parametros : '',
  );
  const mantidos = new URLSearchParams();
  for (const chave of destino.parametros) {
    const valor = recebidos.get(chave);
    if (valor !== null) mantidos.set(chave, valor);
  }
  const busca = mantidos.toString();
  return busca ? `${destino.caminho}?${busca}` : destino.caminho;
}
