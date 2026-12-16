import type { UsuarioAdmin } from '@/features/admin/api/admin';
import type { Situacao, Usuario } from '@/features/auth/api/auth';

export const TELA_ADMIN = '/admin';

export type AcaoAdmin =
  | 'aprovar'
  | 'recusar'
  | 'bloquear'
  | 'desbloquear'
  | 'liberar-login'
  | 'senha-temporaria'
  | 'promover';

type Confirmacao = {
  titulo: string;
  texto: (usuario: Usuario) => string;
  botao: string;
  perigo: boolean;
};

type DescricaoAcao = {
  rotulo: string;
  sucesso: (usuario: Usuario) => string;
  confirmacao?: Confirmacao;
};

export const ACOES: Record<AcaoAdmin, DescricaoAcao> = {
  aprovar: {
    rotulo: 'Aprovar',
    sucesso: (u) => `Cadastro de ${u.nome} aprovado.`,
    confirmacao: {
      titulo: 'Aprovar cadastro',
      texto: (u) =>
        `Antes de aprovar, confirme com ${u.nome}, por fora do sistema (mensagem, ligação ou pessoalmente), que foi essa pessoa quem criou a conta com o e-mail ${u.email}. O cadastro sozinho não comprova que o e-mail pertence a ela.`,
      botao: 'Já confirmei, aprovar',
      perigo: false,
    },
  },
  recusar: {
    rotulo: 'Recusar',
    sucesso: (u) => `Cadastro de ${u.nome} recusado.`,
    confirmacao: {
      titulo: 'Recusar cadastro',
      texto: (u) => `${u.nome} verá que o acesso foi recusado e poderá pedir acesso de novo.`,
      botao: 'Recusar',
      perigo: true,
    },
  },
  bloquear: {
    rotulo: 'Bloquear',
    sucesso: (u) => `${u.nome} foi bloqueado.`,
    confirmacao: {
      titulo: 'Bloquear usuário',
      texto: (u) => `${u.nome} perde o acesso na hora, mesmo que esteja usando o app agora.`,
      botao: 'Bloquear',
      perigo: true,
    },
  },
  desbloquear: {
    rotulo: 'Desbloquear',
    sucesso: (u) => `${u.nome} foi desbloqueado.`,
  },
  // O endpoint continua /liberar-login; na tela, "destravar" deixa claro que não é dar acesso.
  'liberar-login': {
    rotulo: 'Destravar login',
    sucesso: (u) => `Login de ${u.nome} destravado.`,
  },
  'senha-temporaria': {
    rotulo: 'Gerar senha temporária',
    sucesso: (u) => `Senha temporária de ${u.nome} gerada.`,
    confirmacao: {
      titulo: 'Gerar senha temporária',
      texto: (u) =>
        `A senha atual de ${u.nome} para de funcionar e a sessão aberta cai na hora. A nova senha aparece uma única vez: envie para a pessoa por um canal seguro. No primeiro login ela terá que trocá-la.`,
      botao: 'Gerar senha',
      perigo: true,
    },
  },
  promover: {
    rotulo: 'Tornar admin',
    sucesso: (u) => `${u.nome} agora é admin.`,
    confirmacao: {
      titulo: 'Tornar admin',
      texto: (u) =>
        `${u.nome} passa a ter os mesmos poderes que você: aprovar cadastros, bloquear e gerar senha temporária para qualquer usuário, inclusive você, e tornar outras pessoas admin. A promoção não pode ser desfeita; depois, a única forma de tirar esse acesso é bloquear a conta.`,
      botao: 'Tornar admin',
      perigo: true,
    },
  },
};

export function acoesDisponiveis(usuario: UsuarioAdmin, idDoAdmin: string): AcaoAdmin[] {
  const ehOProprioAdmin = usuario.id === idDoAdmin;
  const porSituacao: Record<Situacao, AcaoAdmin[]> = {
    PENDENTE: ehOProprioAdmin ? ['aprovar'] : ['aprovar', 'recusar', 'bloquear'],
    // Senha temporária é o "esqueci minha senha": só faz sentido para quem já pode entrar.
    // Só um USUARIO aprovado pode virar ADMIN; quem já é ADMIN não tem o que promover.
    APROVADO: ehOProprioAdmin
      ? []
      : [
          'bloquear',
          'senha-temporaria',
          ...(usuario.papel === 'USUARIO' ? ['promover' as const] : []),
        ],
    RECUSADO: ehOProprioAdmin ? [] : ['bloquear'],
    BLOQUEADO: ['desbloquear'],
  };
  // Destravar só existe enquanto o login está travado por erros de senha, em qualquer situação.
  const destravar: AcaoAdmin[] = usuario.loginTravado ? ['liberar-login'] : [];
  return [...porSituacao[usuario.situacao], ...destravar];
}

export type FiltroSituacao = Situacao | 'TODOS';

export const FILTROS: readonly { valor: FiltroSituacao; rotulo: string; vazio: string }[] = [
  { valor: 'PENDENTE', rotulo: 'Pendentes', vazio: 'Nenhum cadastro esperando aprovação.' },
  { valor: 'APROVADO', rotulo: 'Aprovados', vazio: 'Nenhum usuário aprovado.' },
  { valor: 'RECUSADO', rotulo: 'Recusados', vazio: 'Nenhum cadastro recusado.' },
  { valor: 'BLOQUEADO', rotulo: 'Bloqueados', vazio: 'Nenhum usuário bloqueado.' },
  { valor: 'TODOS', rotulo: 'Todos', vazio: 'Nenhum usuário cadastrado.' },
];

export function lerFiltro(valor: string | null) {
  return FILTROS.find((f) => f.valor === valor) ?? FILTROS[0];
}
