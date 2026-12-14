import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useLocation } from 'react-router-dom';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { Alerta } from '@/components/ui/Alerta';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { LayoutAuth } from '@/features/auth/components/LayoutAuth';
import { useEntrar } from '@/features/auth/hooks/useAuth';
import { mensagemErroEntrar } from '@/features/auth/lib/errosAuth';
import { esquemaEntrar, type FormEntrar } from '@/features/auth/lib/esquemasAuth';
import { lerEstadoLogin } from '@/features/auth/lib/estadoLogin';
import { TELAS } from '@/features/auth/lib/sessao';

const ID_AJUDA_SENHA = 'ajuda-esqueci-senha';

export function Entrar() {
  const { aviso } = lerEstadoLogin(useLocation().state);
  const [ajudaSenhaAberta, setAjudaSenhaAberta] = useState(false);
  const entrar = useEntrar();
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<FormEntrar>({ resolver: zodResolver(esquemaEntrar) });

  const botaoEsqueciSenha = (
    <button
      type="button"
      aria-expanded={ajudaSenhaAberta}
      aria-controls={ID_AJUDA_SENHA}
      onClick={() => setAjudaSenhaAberta((aberta) => !aberta)}
      className="text-sm font-semibold text-marca hover:text-texto"
    >
      Esqueci a senha
    </button>
  );

  return (
    <LayoutAuth
      titulo="Entrar"
      subtitulo="Acesse sua conta para continuar."
      chamada="Suas finanças, com inteligência."
      descricao="Registre receitas e despesas, acompanhe metas e receba insights sobre seus gastos."
    >
      <form
        noValidate
        className="flex flex-col gap-5"
        onSubmit={handleSubmit((dados) => entrar.mutate(dados))}
      >
        {aviso && !entrar.isError && <Alerta tipo="sucesso">{aviso}</Alerta>}
        {entrar.isError && <Alerta tipo="erro">{mensagemErroEntrar(entrar.error)}</Alerta>}

        <Campo
          rotulo="E-mail"
          type="email"
          placeholder="voce@email.com"
          autoComplete="email"
          erro={errors.email?.message}
          {...register('email')}
        />
        <Campo
          rotulo="Senha"
          type="password"
          autoComplete="current-password"
          acaoDoRotulo={botaoEsqueciSenha}
          erro={errors.senha?.message}
          {...register('senha')}
        />
        {ajudaSenhaAberta && (
          <p
            id={ID_AJUDA_SENHA}
            className="rounded-campo border border-borda bg-superficie p-3 text-sm text-texto-suave"
          >
            Peça ao administrador uma senha temporária. Ao entrar com ela, você vai criar uma senha
            nova.
          </p>
        )}

        <BotaoEnviar enviando={entrar.isPending} textoEnviando="Entrando…">
          Entrar
        </BotaoEnviar>
      </form>

      <p className="text-center text-sm text-texto-suave">
        Não tem conta? <LinkTexto to={TELAS.cadastro}>Criar conta</LinkTexto>
      </p>
    </LayoutAuth>
  );
}
