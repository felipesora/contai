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
  lancamento: (lancamentoId: string) => `/api/lancamentos/${id(lancamentoId)}`,
  transferencias: '/api/transferencias',
  transferencia: (transferenciaId: string) => `/api/transferencias/${id(transferenciaId)}`,
} as const;

export const ROTAS_ADMIN = {
  usuarios: '/api/admin/usuarios',
  acaoUsuario: (id: string, acao: string) =>
    `/api/admin/usuarios/${encodeURIComponent(id)}/${acao}`,
} as const;
