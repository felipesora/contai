import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { Campo } from '@/components/form/Campo';
import { Alerta } from '@/components/ui/Alerta';
import { BotaoSair } from '@/features/auth/components/BotaoSair';
import { LayoutAuth } from '@/features/auth/components/LayoutAuth';
import { useTrocarSenha } from '@/features/auth/hooks/useAuth';
import {
  DICA_SENHA,
  esquemaTrocarSenha,
  type FormTrocarSenha,
} from '@/features/auth/lib/esquemasAuth';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';

const CAMPOS_DO_BACKEND = ['senhaAtual', 'novaSenha'] as const;

export function TrocarSenha() {
  const trocar = useTrocarSenha();
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<FormTrocarSenha>({ resolver: zodResolver(esquemaTrocarSenha) });

  const enviar = handleSubmit(({ senhaAtual, novaSenha }) =>
    trocar.mutate(
      { senhaAtual, novaSenha },
      { onError: (erro) => aplicarErrosDoBackend(erro, setError, CAMPOS_DO_BACKEND) },
    ),
  );

  const mostrarErroGeral =
    trocar.isError && errosDeCampo(trocar.error, CAMPOS_DO_BACKEND).length === 0;

  return (
    <LayoutAuth
      titulo="Crie uma senha nova"
      subtitulo="Você entrou com uma senha temporária. Troque-a para continuar."
    >
      <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
        {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(trocar.error)}</Alerta>}

        <Campo
          rotulo="Senha temporária"
          type="password"
          autoComplete="current-password"
          erro={errors.senhaAtual?.message}
          {...register('senhaAtual')}
        />
        <Campo
          rotulo="Nova senha"
          type="password"
          autoComplete="new-password"
          dica={DICA_SENHA}
          erro={errors.novaSenha?.message}
          {...register('novaSenha')}
        />
        <Campo
          rotulo="Confirmar nova senha"
          type="password"
          autoComplete="new-password"
          erro={errors.confirmacaoSenha?.message}
          {...register('confirmacaoSenha')}
        />

        <BotaoEnviar enviando={trocar.isPending} textoEnviando="Salvando…">
          Salvar senha nova
        </BotaoEnviar>
      </form>
      <BotaoSair />
    </LayoutAuth>
  );
}
