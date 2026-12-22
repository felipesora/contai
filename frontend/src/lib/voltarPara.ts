/** Os nomes dos parâmetros na URL: `/lancamentos?conta=…&tipo=DESPESA&categoria=sem&busca=feira`. */
const CHAVES_FILTRO = ['conta', 'tipo', 'categoria', 'busca'] as const;

/**
 * Para onde voltar depois de editar um lançamento ou de ver uma fatura. Quem abre a tela passa uma chave pelo `state` do
 * `Link` do React Router, e não um endereço pela URL: um `?voltar=` na URL deixaria montar um link que,
 * depois de salvar, leva para outro site. Aqui só uma chave conhecida vira caminho; qualquer outra coisa
 * cai no padrão de cada tela.
 *
 * Os parâmetros da tela de origem (os filtros de Lançamentos) também voltam, mas só os conhecidos, e o
 * caminho é sempre o da chave: o texto recebido nunca vira o começo do endereço.
 */
const DESTINOS = {
  lancamentos: { caminho: '/lancamentos', parametros: CHAVES_FILTRO },
  novoLancamento: { caminho: '/lancamentos/novo', parametros: [] },
  cartoes: { caminho: '/cartoes', parametros: [] },
  fatura: { caminho: '/cartoes/:cartaoId', parametros: ['fatura'] },
  parceladas: { caminho: '/cartoes/:cartaoId/parceladas', parametros: [] },
} as const;

export type Origem = keyof typeof DESTINOS;

export type EstadoDeVolta = { voltarPara: Origem; parametros?: string };

/** `parametros` é a query string da tela de origem, como `location.search` ou `URLSearchParams`. */
export function estadoDeVolta(origem: Origem, parametros?: string): EstadoDeVolta {
  return parametros ? { voltarPara: origem, parametros } : { voltarPara: origem };
}

/**
 * `estado` é o `location.state`, que pode ser qualquer coisa. `cartaoId` é o da tela, e não vem do estado; sem ele, as
 * origens de um cartão caem no padrão.
 */
export function destinoDeVolta(estado: unknown, padrao: string, cartaoId?: string): string {
  if (typeof estado !== 'object' || estado === null || !('voltarPara' in estado)) return padrao;
  const origem = estado.voltarPara;
  if (typeof origem !== 'string' || !Object.hasOwn(DESTINOS, origem)) return padrao;

  const destino = DESTINOS[origem as Origem];
  if (destino.caminho.includes(':cartaoId') && !cartaoId) return padrao;
  const caminho = destino.caminho.replace(':cartaoId', encodeURIComponent(cartaoId ?? ''));
  const recebidos = new URLSearchParams(
    'parametros' in estado && typeof estado.parametros === 'string' ? estado.parametros : '',
  );
  const mantidos = new URLSearchParams();
  for (const chave of destino.parametros) {
    const valor = recebidos.get(chave);
    if (valor !== null) mantidos.set(chave, valor);
  }
  const busca = mantidos.toString();
  return busca ? `${caminho}?${busca}` : caminho;
}
