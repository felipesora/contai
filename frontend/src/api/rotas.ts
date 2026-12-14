export const ROTAS_AUTH = {
  login: '/api/auth/login',
  cadastro: '/api/auth/cadastro',
  refresh: '/api/auth/refresh',
  logout: '/api/auth/logout',
  me: '/api/auth/me',
  trocarSenha: '/api/auth/trocar-senha',
  solicitarAcesso: '/api/auth/solicitar-acesso',
} as const;

export const ROTAS_ADMIN = {
  usuarios: '/api/admin/usuarios',
  acaoUsuario: (id: string, acao: string) =>
    `/api/admin/usuarios/${encodeURIComponent(id)}/${acao}`,
} as const;
