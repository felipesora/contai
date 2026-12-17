import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { BotaoEnviar } from '@/components/form/BotaoEnviar';
import { CampoSenha } from '@/components/form/CampoSenha';
import { Alerta } from '@/components/ui/Alerta';
import { useTrocarSenha } from '@/features/auth/hooks/useAuth';
import {
  DICA_SENHA,
  esquemaAlterarSenha,
  esquemaTrocarSenha,
  type FormTrocarSenha,
} from '@/features/auth/lib/esquemasAuth';
import { aplicarErrosDoBackend, errosDeCampo, mensagemErro } from '@/lib/errosApi';

const CAMPOS_DO_BACKEND = ['senhaAtual', 'novaSenha'] as const;

const VARIANTES = {
  temporaria: {
    esquema: esquemaTrocarSenha,
    rotulo: 'Senha temporária',
    placeholder: 'Digite a senha temporária',
  },
  atual: {
    esquema: esquemaAlterarSenha,
    rotulo: 'Senha atual',
    placeholder: 'Digite sua senha atual',
  },
} as const;

type Props = {
  /** `temporaria`: troca obrigatória depois da senha gerada pelo ADMIN. `atual`: troca por vontade própria. */
  senhaAtual: keyof typeof VARIANTES;
  /** Mostrada depois de salvar, para quem continua na tela. */
  mensagemSucesso?: string;
};

/** O mesmo `POST /api/auth/trocar-senha` serve às duas trocas; a API devolve uma sessão nova. */
export function FormularioTrocarSenha({ senhaAtual, mensagemSucesso }: Props) {
  const variante = VARIANTES[senhaAtual];
  const trocar = useTrocarSenha();
  const [salvou, setSalvou] = useState(false);
  const {
    register,
    handleSubmit,
    setError,
    reset,
    formState: { errors },
  } = useForm<FormTrocarSenha>({ resolver: zodResolver(variante.esquema) });

  const enviar = handleSubmit(({ senhaAtual: atual, novaSenha }) => {
    setSalvou(false);
    trocar.mutate(
      { senhaAtual: atual, novaSenha },
      {
        onSuccess: () => {
          reset();
          setSalvou(true);
        },
        onError: (erro) => aplicarErrosDoBackend(erro, setError, CAMPOS_DO_BACKEND),
      },
    );
  });

  const mostrarErroGeral =
    trocar.isError && errosDeCampo(trocar.error, CAMPOS_DO_BACKEND).length === 0;

  return (
    <form noValidate className="flex flex-col gap-4.5" onSubmit={enviar}>
      {mostrarErroGeral && <Alerta tipo="erro">{mensagemErro(trocar.error)}</Alerta>}
      {salvou && mensagemSucesso && <Alerta tipo="sucesso">{mensagemSucesso}</Alerta>}

      <CampoSenha
        rotulo={variante.rotulo}
        placeholder={variante.placeholder}
        autoComplete="current-password"
        erro={errors.senhaAtual?.message}
        {...register('senhaAtual')}
      />
      <CampoSenha
        rotulo="Nova senha"
        placeholder="Crie uma senha"
        autoComplete="new-password"
        dica={DICA_SENHA}
        erro={errors.novaSenha?.message}
        {...register('novaSenha')}
      />
      <CampoSenha
        rotulo="Confirmar nova senha"
        placeholder="Repita a senha"
        autoComplete="new-password"
        erro={errors.confirmacaoSenha?.message}
        {...register('confirmacaoSenha')}
      />

      <BotaoEnviar enviando={trocar.isPending} textoEnviando="Salvando…">
        Salvar senha nova
      </BotaoEnviar>
    </form>
  );
}
