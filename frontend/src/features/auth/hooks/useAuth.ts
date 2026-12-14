import { useMutation, useQueryClient } from '@tanstack/react-query';
import { cadastrar, entrar, type DadosCadastro } from '@/features/auth/api/auth';
import { CHAVE_SESSAO } from './useSessao';

export function useEntrar() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: entrar,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CHAVE_SESSAO }),
  });
}

export function useCadastrar() {
  const queryClient = useQueryClient();
  return useMutation({
    // A conta já existe se o login automático falhar: a tela manda para o login em vez de mostrar erro.
    mutationFn: async (dados: DadosCadastro) => {
      await cadastrar(dados);
      try {
        await entrar({ email: dados.email, senha: dados.senha });
        return { entrou: true };
      } catch {
        return { entrou: false };
      }
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: CHAVE_SESSAO }),
  });
}
