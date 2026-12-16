import { usuarioAdminFalso } from '@/test/usuarios';
import { filtrarUsuarios } from './pesquisaUsuarios';

const joao = usuarioAdminFalso({ id: '1', nome: 'João da Silva', email: 'jsilva@exemplo.com' });
const ana = usuarioAdminFalso({ id: '2', nome: 'Ana Souza', email: 'ANA.SOUZA@Exemplo.com' });
const usuarios = [joao, ana];

const ids = (texto: string) => filtrarUsuarios(usuarios, texto).map((u) => u.id);

describe('filtrarUsuarios', () => {
  it('texto vazio ou só com espaços não filtra', () => {
    expect(ids('')).toEqual(['1', '2']);
    expect(ids('   ')).toEqual(['1', '2']);
  });

  it('ignora acentos, maiúsculas e espaços nas pontas', () => {
    expect(ids('joao')).toEqual(['1']);
    expect(ids('  JOÃO ')).toEqual(['1']);
    expect(ids('souza')).toEqual(['2']);
  });

  it('procura também no e-mail, sem diferenciar maiúsculas', () => {
    expect(ids('jsilva@')).toEqual(['1']);
    expect(ids('ana.souza@exemplo')).toEqual(['2']);
  });

  it('acha parte do nome', () => {
    expect(ids('da sil')).toEqual(['1']);
  });

  it('sem resultado devolve lista vazia', () => {
    expect(ids('carlos')).toEqual([]);
  });
});
