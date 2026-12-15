import { usuarioFalso } from '@/test/usuarios';
import { acoesDisponiveis, lerFiltro } from './acoesUsuario';

const ID_ADMIN = 'admin-1';

describe('acoesDisponiveis', () => {
  it('pendente pode ser aprovado, recusado ou bloqueado', () => {
    expect(acoesDisponiveis(usuarioFalso({ situacao: 'PENDENTE' }), ID_ADMIN)).toEqual([
      'aprovar',
      'recusar',
      'bloquear',
      'liberar-login',
    ]);
  });

  it('aprovado pode ser bloqueado, receber senha temporária ou virar admin', () => {
    expect(acoesDisponiveis(usuarioFalso({ situacao: 'APROVADO' }), ID_ADMIN)).toEqual([
      'bloquear',
      'senha-temporaria',
      'promover',
      'liberar-login',
    ]);
  });

  it('outro ADMIN aprovado não pode ser promovido de novo', () => {
    const outroAdmin = usuarioFalso({ id: 'admin-2', papel: 'ADMIN', situacao: 'APROVADO' });
    expect(acoesDisponiveis(outroAdmin, ID_ADMIN)).toEqual([
      'bloquear',
      'senha-temporaria',
      'liberar-login',
    ]);
  });

  it.each(['PENDENTE', 'RECUSADO', 'BLOQUEADO'] as const)(
    'quem está %s não pode virar admin',
    (situacao) => {
      expect(acoesDisponiveis(usuarioFalso({ situacao }), ID_ADMIN)).not.toContain('promover');
    },
  );

  it('recusado só pode ser bloqueado', () => {
    expect(acoesDisponiveis(usuarioFalso({ situacao: 'RECUSADO' }), ID_ADMIN)).toEqual([
      'bloquear',
      'liberar-login',
    ]);
  });

  it('bloqueado pode ser desbloqueado', () => {
    expect(acoesDisponiveis(usuarioFalso({ situacao: 'BLOQUEADO' }), ID_ADMIN)).toEqual([
      'desbloquear',
      'liberar-login',
    ]);
  });

  it('o ADMIN não pode bloquear, recusar nem gerar senha temporária para si mesmo', () => {
    const proprio = usuarioFalso({ id: ID_ADMIN, papel: 'ADMIN', situacao: 'APROVADO' });
    expect(acoesDisponiveis(proprio, ID_ADMIN)).toEqual(['liberar-login']);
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
