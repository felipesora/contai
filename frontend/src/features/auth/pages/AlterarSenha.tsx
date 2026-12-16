import { TituloPagina } from '@/components/ui/TituloPagina';
import { FormularioTrocarSenha } from '@/features/auth/components/FormularioTrocarSenha';

/** Troca por vontade própria, dentro do app. A troca obrigatória fica em /trocar-senha. */
export function AlterarSenha() {
  return (
    <section className="max-w-lg space-y-6">
      <TituloPagina titulo="Alterar senha" />
      <header className="space-y-2">
        <h1 className="text-2xl font-bold">Alterar senha</h1>
        <p className="text-texto-suave">
          Depois de salvar, os outros aparelhos conectados precisarão entrar de novo. Este continua
          conectado.
        </p>
        <p className="text-sm text-texto-suave">
          Errar a senha atual várias vezes trava o login por 15 minutos, como na tela de entrar.
        </p>
      </header>
      <FormularioTrocarSenha
        senhaAtual="atual"
        mensagemSucesso="Senha alterada. Nos outros aparelhos, será preciso entrar de novo."
      />
    </section>
  );
}
