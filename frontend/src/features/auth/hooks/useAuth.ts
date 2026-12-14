import { useMutation, useQueryClient } from '@tanstack/react-query';
import {
  cadastrar,
  entrar,
  sair,
  solicitarAcesso,
  trocarSenha,
  type DadosCadastro,
} from '@/features/auth/api/auth';
import { CHAVE_SESSAO, encerrarSessaoNoCache } from './useSessao';

// Ações que mudam a sessão buscam o /me de novo: o guarda de rota leva para a tela certa.
function useAcaoQueAtualizaSessao<TDados, TResultado>(
  acao: (dados: TDados) => Promise<TResultado>,
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: acao,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CHAVE_SESSAO }),
  });
}

export function useEntrar() {
  return useAcaoQueAtualizaSessao(entrar);
}

export function useCadastrar() {
  // Se o login automático falhar, a conta já existe: a tela manda para o login em vez de mostrar erro.
  return useAcaoQueAtualizaSessao(async (dados: DadosCadastro) => {
    await cadastrar(dados);
    try {
      await entrar({ email: dados.email, senha: dados.senha });
      return { entrou: true };
    } catch {
      return { entrou: false };
    }
  });
}

export function useTrocarSenha() {
  return useAcaoQueAtualizaSessao(trocarSenha);
}

export function useSolicitarAcesso() {
  return useAcaoQueAtualizaSessao<void, void>(solicitarAcesso);
}

export function useSair() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: sair,
    onSuccess: () => encerrarSessaoNoCache(queryClient),
  });
}
