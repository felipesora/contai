import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useNavigate } from 'react-router-dom';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { CampoSenha } from '@/components/form/CampoSenha';
import { Alerta } from '@/components/ui/Alerta';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { LayoutAuth } from '@/features/auth/components/LayoutAuth';
import { useCadastrar } from '@/features/auth/hooks/useAuth';
import { DICA_SENHA, esquemaCadastro, type FormCadastro } from '@/features/auth/lib/esquemasAuth';
import type { EstadoTelaLogin } from '@/features/auth/lib/estadoLogin';
import { TELAS } from '@/features/auth/lib/sessao';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';

const CAMPOS_DO_BACKEND = ['nome', 'email', 'senha'] as const;
const AVISO_CONTA_CRIADA: EstadoTelaLogin = {
  aviso: 'Conta criada. Entre com seu e-mail e senha.',
};

export function Cadastro() {
  const navigate = useNavigate();
  const cadastrar = useCadastrar();
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<FormCadastro>({ resolver: zodResolver(esquemaCadastro) });

  const enviar = handleSubmit(({ nome, email, senha }) =>
    cadastrar.mutate(
      { nome, email, senha },
      {
        onSuccess: ({ entrou }) => {
          if (!entrou) navigate(TELAS.login, { state: AVISO_CONTA_CRIADA });
        },
        onError: (erro) => aplicarErrosDoBackend(erro, setError, CAMPOS_DO_BACKEND),
      },
    ),
  );

  const mostrarErroGeral =
    cadastrar.isError && errosDeCampo(cadastrar.error, CAMPOS_DO_BACKEND).length === 0;

  return (
    <LayoutAuth
      titulo="Criar conta"
      subtitulo="Preencha seus dados para começar."
      chamada="Comece a organizar seu dinheiro hoje."
      descricao="Crie sua conta e acompanhe receitas, despesas e cartões em um só lugar."
    >
      <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
        {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(cadastrar.error)}</Alerta>}

        <Campo
          rotulo="Nome completo"
          placeholder="Seu nome"
          autoComplete="name"
          erro={errors.nome?.message}
          {...register('nome')}
        />
        <Campo
          rotulo="E-mail"
          type="email"
          placeholder="voce@email.com"
          autoComplete="email"
          erro={errors.email?.message}
          {...register('email')}
        />
        <CampoSenha
          rotulo="Senha"
          placeholder="Crie uma senha"
          autoComplete="new-password"
          dica={DICA_SENHA}
          erro={errors.senha?.message}
          {...register('senha')}
        />
        <CampoSenha
          rotulo="Confirmar senha"
          placeholder="Repita a senha"
          autoComplete="new-password"
          erro={errors.confirmacaoSenha?.message}
          {...register('confirmacaoSenha')}
        />

        <BotaoEnviar enviando={cadastrar.isPending} textoEnviando="Criando conta…">
          Criar conta
        </BotaoEnviar>
      </form>

      <p className="text-center text-sm text-texto-suave">
        Já tem conta? <LinkTexto to={TELAS.login}>Entrar</LinkTexto>
      </p>
    </LayoutAuth>
  );
}
