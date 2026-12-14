import type { Usuario } from '@/features/auth/api/auth';

export function usuarioFalso(dados: Partial<Usuario> = {}): Usuario {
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

/** /me que devolve o usuário da vez: o teste troca a sessão mudando o retorno de `atual`. */
export function sessaoMutavel(inicial: Usuario | null) {
  let atual = inicial;
  return {
    definir: (usuario: Usuario | null) => {
      atual = usuario;
    },
    responder: () => (atual ? Response.json(atual) : new Response(null, { status: 401 })),
  };
}
