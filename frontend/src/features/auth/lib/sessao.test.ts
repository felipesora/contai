import type { Usuario } from '@/features/auth/api/auth';
import { destinoDaSessao, TELAS } from './sessao';

function usuario(dados: Partial<Usuario> = {}): Usuario {
  return {
    id: '1',
    nome: 'Ana',
    email: 'ana@exemplo.com',
    papel: 'USUARIO',
    situacao: 'APROVADO',
    senhaTemporaria: false,
    criadoEm: '2026-12-01T00:00:00Z',
    ...dados,
  };
}

describe('destinoDaSessao', () => {
  it('sem sessão vai para o login', () => {
    expect(destinoDaSessao(null)).toBe(TELAS.login);
  });

  it('aprovado vai para o início', () => {
    expect(destinoDaSessao(usuario())).toBe(TELAS.inicio);
  });

  it('pendente vai para a tela de espera', () => {
    expect(destinoDaSessao(usuario({ situacao: 'PENDENTE' }))).toBe(TELAS.aguardandoAprovacao);
  });

  it('recusado vai para a tela de recusa', () => {
    expect(destinoDaSessao(usuario({ situacao: 'RECUSADO' }))).toBe(TELAS.acessoRecusado);
  });

  it('bloqueado é tratado como sem sessão', () => {
    expect(destinoDaSessao(usuario({ situacao: 'BLOQUEADO' }))).toBe(TELAS.login);
  });

  it('senha temporária vem antes da situação', () => {
    expect(destinoDaSessao(usuario({ papel: 'ADMIN', senhaTemporaria: true }))).toBe(
      TELAS.trocarSenha,
    );
  });
});
