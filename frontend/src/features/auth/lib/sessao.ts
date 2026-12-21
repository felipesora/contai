import type { Usuario } from '@/features/auth/api/auth';

export const TELAS = {
  login: '/login',
  cadastro: '/cadastro',
  trocarSenha: '/trocar-senha',
  configuracoes: '/configuracoes',
  aguardandoAprovacao: '/aguardando-aprovacao',
  acessoRecusado: '/acesso-recusado',
  inicio: '/',
} as const;

export const TELAS_DE_SITUACAO: readonly string[] = [
  TELAS.trocarSenha,
  TELAS.aguardandoAprovacao,
  TELAS.acessoRecusado,
];

export function destinoDaSessao(usuario: Usuario | null): string {
  if (!usuario) return TELAS.login;
  if (usuario.senhaTemporaria) return TELAS.trocarSenha;

  switch (usuario.situacao) {
    case 'APROVADO':
      return TELAS.inicio;
    case 'PENDENTE':
      return TELAS.aguardandoAprovacao;
    case 'RECUSADO':
      return TELAS.acessoRecusado;
    case 'BLOQUEADO':
      return TELAS.login;
  }
}
