export const ROTAS_AUTH = {
  login: '/api/auth/login',
  cadastro: '/api/auth/cadastro',
  refresh: '/api/auth/refresh',
  logout: '/api/auth/logout',
  me: '/api/auth/me',
  trocarSenha: '/api/auth/trocar-senha',
  solicitarAcesso: '/api/auth/solicitar-acesso',
} as const;

const id = (valor: string) => encodeURIComponent(valor);

export const ROTAS_CONTAS = {
  contas: '/api/contas',
  conta: (contaId: string) => `/api/contas/${id(contaId)}`,
  saldoHoje: (contaId: string) => `/api/contas/${id(contaId)}/saldo-hoje`,
  arquivadas: '/api/contas?arquivadas=true',
  arquivar: (contaId: string) => `/api/contas/${id(contaId)}/arquivar`,
  desarquivar: (contaId: string) => `/api/contas/${id(contaId)}/desarquivar`,
} as const;

export const ROTAS_LANCAMENTOS = {
  lancamentos: '/api/lancamentos',
  extrato: (contaId: string, mes: string) =>
    `/api/lancamentos?${new URLSearchParams({ contaId, mes })}`,
  doMes: (mes: string) => `/api/lancamentos/do-mes?${new URLSearchParams({ mes })}`,
  lancamento: (lancamentoId: string) => `/api/lancamentos/${id(lancamentoId)}`,
  categoria: (lancamentoId: string) => `/api/lancamentos/${id(lancamentoId)}/categoria`,
  transferencias: '/api/transferencias',
  transferencia: (transferenciaId: string) => `/api/transferencias/${id(transferenciaId)}`,
} as const;

export const ROTAS_CATEGORIAS = {
  categorias: '/api/categorias',
  arquivadas: '/api/categorias?arquivadas=true',
  categoria: (categoriaId: string) => `/api/categorias/${id(categoriaId)}`,
  arquivar: (categoriaId: string) => `/api/categorias/${id(categoriaId)}/arquivar`,
  desarquivar: (categoriaId: string) => `/api/categorias/${id(categoriaId)}/desarquivar`,
  totais: (mes: string) => `/api/categorias/totais?${new URLSearchParams({ mes })}`,
} as const;

export const ROTAS_RECORRENCIAS = {
  recorrencias: '/api/recorrencias',
  encerradas: '/api/recorrencias?encerradas=true',
  recorrencia: (recorrenciaId: string) => `/api/recorrencias/${id(recorrenciaId)}`,
  encerrar: (recorrenciaId: string) => `/api/recorrencias/${id(recorrenciaId)}/encerrar`,
  previstos: (mes: string) => `/api/recorrencias/previstos?${new URLSearchParams({ mes })}`,
  primeiraData: (parametros: Record<string, string>) =>
    `/api/recorrencias/primeira-data?${new URLSearchParams(parametros)}`,
  previsto: (recorrenciaId: string, mesReferencia: string, acao: string) =>
    `/api/recorrencias/${id(recorrenciaId)}/previstos/${id(mesReferencia)}/${acao}`,
} as const;

export const ROTAS_CARTOES = {
  cartoes: '/api/cartoes',
  arquivados: '/api/cartoes?arquivados=true',
  cartao: (cartaoId: string) => `/api/cartoes/${id(cartaoId)}`,
  arquivar: (cartaoId: string) => `/api/cartoes/${id(cartaoId)}/arquivar`,
  desarquivar: (cartaoId: string) => `/api/cartoes/${id(cartaoId)}/desarquivar`,
  datas: (parametros: Record<string, string>) =>
    `/api/cartoes/datas?${new URLSearchParams(parametros)}`,
  faturas: (cartaoId: string) => `/api/cartoes/${id(cartaoId)}/faturas`,
  fatura: (cartaoId: string, mes: string) => `/api/cartoes/${id(cartaoId)}/faturas/${id(mes)}`,
  datasDaFatura: (cartaoId: string, mes: string) =>
    `/api/cartoes/${id(cartaoId)}/faturas/${id(mes)}/datas`,
  parceladas: (cartaoId: string) => `/api/cartoes/${id(cartaoId)}/parceladas`,
  faturaDaCompra: (cartaoId: string, data: string) =>
    `/api/cartoes/${id(cartaoId)}/fatura-da-compra?${new URLSearchParams({ data })}`,
  pagar: (cartaoId: string, mes: string) => `/api/cartoes/${id(cartaoId)}/faturas/${id(mes)}/pagar`,
  comprasPagas: (mes: string) => `/api/cartoes/compras-pagas?${new URLSearchParams({ mes })}`,
  compras: (cartaoId: string) => `/api/cartoes/${id(cartaoId)}/compras`,
  comprasEmAndamento: (cartaoId: string) => `/api/cartoes/${id(cartaoId)}/compras/em-andamento`,
  compra: (compraId: string) => `/api/compras/${id(compraId)}`,
  categoriaDaCompra: (compraId: string) => `/api/compras/${id(compraId)}/categoria`,
} as const;

export const ROTAS_INVESTIMENTOS = {
  investimentos: '/api/investimentos',
  arquivados: '/api/investimentos?arquivados=true',
  investimento: (produtoId: string) => `/api/investimentos/${id(produtoId)}`,
  arquivar: (produtoId: string) => `/api/investimentos/${id(produtoId)}/arquivar`,
  desarquivar: (produtoId: string) => `/api/investimentos/${id(produtoId)}/desarquivar`,
  aplicacoes: (produtoId: string) => `/api/investimentos/${id(produtoId)}/aplicacoes`,
  resgates: (produtoId: string) => `/api/investimentos/${id(produtoId)}/resgates`,
  movimentacao: (produtoId: string, transferenciaId: string) =>
    `/api/investimentos/${id(produtoId)}/movimentacoes/${id(transferenciaId)}`,
  valores: (produtoId: string) => `/api/investimentos/${id(produtoId)}/valores`,
  valor: (produtoId: string, valorId: string) =>
    `/api/investimentos/${id(produtoId)}/valores/${id(valorId)}`,
} as const;

export const ROTAS_PAINEL = {
  saldos: (mes: string) => `/api/painel/saldos?${new URLSearchParams({ mes })}`,
  meses: (ano: number) => `/api/painel/meses?${new URLSearchParams({ ano: String(ano) })}`,
  gastosPorCategoria: (mes: string) =>
    `/api/painel/gastos-por-categoria?${new URLSearchParams({ mes })}`,
  vencimentos: '/api/painel/vencimentos',
  faturasPrevistas: '/api/painel/faturas-previstas',
  possoComprar: (parametros: Record<string, string>) =>
    `/api/painel/posso-comprar?${new URLSearchParams(parametros)}`,
} as const;

export const ROTAS_ADMIN = {
  usuarios: '/api/admin/usuarios',
  acaoUsuario: (id: string, acao: string) =>
    `/api/admin/usuarios/${encodeURIComponent(id)}/${acao}`,
} as const;
