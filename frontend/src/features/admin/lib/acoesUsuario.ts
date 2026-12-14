import type { Situacao, Usuario } from '@/features/auth/api/auth';

export const TELA_ADMIN = '/admin';

export type AcaoAdmin =
  'aprovar' | 'recusar' | 'bloquear' | 'desbloquear' | 'liberar-login' | 'senha-temporaria';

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
  'liberar-login': {
    rotulo: 'Liberar login',
    sucesso: (u) => `Login de ${u.nome} liberado.`,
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
};

export function acoesDisponiveis(usuario: Usuario, idDoAdmin: string): AcaoAdmin[] {
  const ehOProprioAdmin = usuario.id === idDoAdmin;
  const porSituacao: Record<Situacao, AcaoAdmin[]> = {
    PENDENTE: ehOProprioAdmin ? ['aprovar'] : ['aprovar', 'recusar', 'bloquear'],
    // Senha temporária é o "esqueci minha senha": só faz sentido para quem já pode entrar.
    APROVADO: ehOProprioAdmin ? [] : ['bloquear', 'senha-temporaria'],
    RECUSADO: ehOProprioAdmin ? [] : ['bloquear'],
    BLOQUEADO: ['desbloquear'],
  };
  return [...porSituacao[usuario.situacao], 'liberar-login'];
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
