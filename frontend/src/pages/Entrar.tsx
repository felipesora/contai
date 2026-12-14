import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link, useLocation } from 'react-router-dom';
import { TelaAuth } from '@/components/auth/TelaAuth';
import { AlertaErro } from '@/components/form/AlertaErro';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { useEntrar } from '@/hooks/useAuth';
import { mensagemErroEntrar } from '@/lib/errosAuth';
import { esquemaEntrar, type FormEntrar } from '@/lib/esquemasAuth';
import { TELAS } from '@/lib/sessao';

export function Entrar() {
  const aviso = (useLocation().state as { aviso?: string } | null)?.aviso;
  const entrar = useEntrar();
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<FormEntrar>({ resolver: zodResolver(esquemaEntrar) });

  return (
    <TelaAuth titulo="Entrar">
      <form
        noValidate
        className="space-y-4"
        onSubmit={handleSubmit((dados) => entrar.mutate(dados))}
      >
        {aviso && !entrar.isError && (
          <p className="rounded-md bg-emerald-50 p-3 text-sm text-emerald-700">{aviso}</p>
        )}
        {entrar.isError && <AlertaErro mensagem={mensagemErroEntrar(entrar.error)} />}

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
          autoComplete="current-password"
          erro={errors.senha?.message}
          {...register('senha')}
        />

        <BotaoEnviar enviando={entrar.isPending} textoEnviando="Entrando…">
          Entrar
        </BotaoEnviar>
      </form>

      <p className="text-center text-sm text-slate-600">
        Não tem conta?{' '}
        <Link to={TELAS.cadastro} className="font-medium text-emerald-700 underline">
          Criar conta
        </Link>
      </p>
    </TelaAuth>
  );
}
