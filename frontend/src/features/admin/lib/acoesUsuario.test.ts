import { usuarioAdminFalso } from '@/test/usuarios';
import { acoesDisponiveis, lerFiltro } from './acoesUsuario';

const ID_ADMIN = 'admin-1';

describe('acoesDisponiveis', () => {
  it('pendente pode ser aprovado, recusado ou bloqueado', () => {
    expect(acoesDisponiveis(usuarioAdminFalso({ situacao: 'PENDENTE' }), ID_ADMIN)).toEqual([
      'aprovar',
      'recusar',
      'bloquear',
    ]);
  });

  it('aprovado pode ser bloqueado, receber senha temporária ou virar admin', () => {
    expect(acoesDisponiveis(usuarioAdminFalso({ situacao: 'APROVADO' }), ID_ADMIN)).toEqual([
      'bloquear',
      'senha-temporaria',
      'promover',
    ]);
  });

  it('outro ADMIN aprovado não pode ser promovido de novo', () => {
    const outroAdmin = usuarioAdminFalso({ id: 'admin-2', papel: 'ADMIN', situacao: 'APROVADO' });
    expect(acoesDisponiveis(outroAdmin, ID_ADMIN)).toEqual(['bloquear', 'senha-temporaria']);
  });

  it.each(['PENDENTE', 'RECUSADO', 'BLOQUEADO'] as const)(
    'quem está %s não pode virar admin',
    (situacao) => {
      expect(acoesDisponiveis(usuarioAdminFalso({ situacao }), ID_ADMIN)).not.toContain('promover');
    },
  );

  it('recusado só pode ser bloqueado', () => {
    expect(acoesDisponiveis(usuarioAdminFalso({ situacao: 'RECUSADO' }), ID_ADMIN)).toEqual([
      'bloquear',
    ]);
  });

  it('bloqueado pode ser desbloqueado', () => {
    expect(acoesDisponiveis(usuarioAdminFalso({ situacao: 'BLOQUEADO' }), ID_ADMIN)).toEqual([
      'desbloquear',
    ]);
  });

  it('o ADMIN não tem nenhuma ação sobre si mesmo enquanto o login não está travado', () => {
    const proprio = usuarioAdminFalso({ id: ID_ADMIN, papel: 'ADMIN', situacao: 'APROVADO' });
    expect(acoesDisponiveis(proprio, ID_ADMIN)).toEqual([]);
  });

  it.each(['PENDENTE', 'APROVADO', 'RECUSADO', 'BLOQUEADO'] as const)(
    'quem está %s com o login travado pode ter o login destravado',
    (situacao) => {
      const travado = usuarioAdminFalso({ situacao, loginTravado: true });
      expect(acoesDisponiveis(travado, ID_ADMIN)).toContain('liberar-login');
    },
  );

  it.each(['PENDENTE', 'APROVADO', 'RECUSADO', 'BLOQUEADO'] as const)(
    'quem está %s sem o login travado não tem "destravar login"',
    (situacao) => {
      expect(acoesDisponiveis(usuarioAdminFalso({ situacao }), ID_ADMIN)).not.toContain(
        'liberar-login',
      );
    },
  );

  it('destravar login vem por último, depois das ações da situação', () => {
    const travado = usuarioAdminFalso({ situacao: 'PENDENTE', loginTravado: true });
    expect(acoesDisponiveis(travado, ID_ADMIN)).toEqual([
      'aprovar',
      'recusar',
      'bloquear',
      'liberar-login',
    ]);
  });
});

describe('lerFiltro', () => {
  it('usa o filtro da URL quando é válido', () => {
    expect(lerFiltro('BLOQUEADO').valor).toBe('BLOQUEADO');
    expect(lerFiltro('TODOS').valor).toBe('TODOS');
  });

  it('cai em PENDENTE quando a URL não tem filtro ou tem um inválido', () => {
    expect(lerFiltro(null).valor).toBe('PENDENTE');
    expect(lerFiltro('qualquer-coisa').valor).toBe('PENDENTE');
  });
});
