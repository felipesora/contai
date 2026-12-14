import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, useNavigate } from 'react-router-dom';
import { ApiError } from '@/api/client';
import { TelaAuth } from '@/components/auth/TelaAuth';
import { AlertaErro } from '@/components/form/AlertaErro';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { useCadastrar } from '@/hooks/useAuth';
import { mensagemErro } from '@/lib/errosAuth';
import { esquemaCadastro, type FormCadastro } from '@/lib/esquemasAuth';
import { TELAS } from '@/lib/sessao';

const CAMPOS: readonly (keyof FormCadastro)[] = ['nome', 'email', 'senha'];

export function Cadastro() {
  const navigate = useNavigate();
  const cadastrar = useCadastrar();
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<FormCadastro>({ resolver: zodResolver(esquemaCadastro) });

  const enviar = handleSubmit((dados) =>
    cadastrar.mutate(dados, {
      onSuccess: ({ entrou }) => {
        if (!entrou) {
          navigate(TELAS.login, {
            state: { aviso: 'Conta criada. Entre com seu e-mail e senha.' },
          });
        }
      },
      onError: (erro) => {
        if (erro instanceof ApiError) {
          erro.corpo?.campos?.forEach(({ campo, mensagem }) => {
            if (CAMPOS.includes(campo as keyof FormCadastro)) {
              setError(campo as keyof FormCadastro, { message: mensagem });
            }
          });
        }
      },
    }),
  );

  const temErroDeCampoDoBackend =
    cadastrar.error instanceof ApiError && (cadastrar.error.corpo?.campos?.length ?? 0) > 0;

  return (
    <TelaAuth titulo="Criar conta">
      <form noValidate className="space-y-4" onSubmit={enviar}>
        {cadastrar.isError && !temErroDeCampoDoBackend && (
          <AlertaErro mensagem={mensagemErro(cadastrar.error)} />
        )}

        <Campo
          rotulo="Nome"
          autoComplete="name"
          erro={errors.nome?.message}
          {...register('nome')}
        />
        <Campo
          rotulo="E-mail"
          type="email"
          autoComplete="email"
          erro={errors.email?.message}
          {...register('email')}
        />
        <Campo
          rotulo="Senha"
          type="password"
          autoComplete="new-password"
          erro={errors.senha?.message}
          {...register('senha')}
        />
        <p className="text-xs text-slate-500">No mínimo 10 caracteres.</p>

        <BotaoEnviar enviando={cadastrar.isPending} textoEnviando="Criando conta…">
          Criar conta
        </BotaoEnviar>
      </form>

      <p className="text-center text-sm text-slate-600">
        Já tem conta?{' '}
        <Link to={TELAS.login} className="font-medium text-emerald-700 underline">
          Entrar
        </Link>
      </p>
    </TelaAuth>
  );
}
