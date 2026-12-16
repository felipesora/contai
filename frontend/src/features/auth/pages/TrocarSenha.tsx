import { BotaoSair } from '@/features/auth/components/BotaoSair';
import { FormularioTrocarSenha } from '@/features/auth/components/FormularioTrocarSenha';
import { LayoutAuth } from '@/features/auth/components/LayoutAuth';

/** Troca obrigatória: quem entrou com senha temporária só sai daqui trocando a senha ou saindo. */
export function TrocarSenha() {
  return (
    <LayoutAuth
      titulo="Crie uma senha nova"
      subtitulo="Você entrou com uma senha temporária. Troque-a para continuar."
    >
      <FormularioTrocarSenha senhaAtual="temporaria" />
      <BotaoSair />
    </LayoutAuth>
  );
}
