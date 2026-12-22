import { useId, type ReactNode } from 'react';
import { EscolhaDeTema } from '@/components/form/EscolhaDeTema';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Card } from '@/components/ui/Card';
import { FormularioTrocarSenha } from '@/features/auth/components/FormularioTrocarSenha';
import { InstalarApp } from '@/features/auth/components/InstalarApp';
import { useSessao } from '@/features/auth/hooks/useSessao';
import { useInstalacao } from '@/hooks/useInstalacao';
import { useValoresOcultos } from '@/hooks/useValoresOcultos';
import { ocultarValores } from '@/lib/valoresOcultos';

export function Configuracoes() {
  const { data: usuario } = useSessao();
  const formaDeInstalar = useInstalacao();
  return (
    <section className="mx-auto max-w-3xl space-y-5">
      <CabecalhoTela titulo="Configurações" />

      <Secao titulo="Aparência" descricao="Escolha como o ContAI aparece neste aparelho.">
        <EscolhaDeTema />
        <OcultarValores />
      </Secao>

      {formaDeInstalar !== 'instalado' && (
        <Secao titulo="Instalar o app" descricao="Abra o ContAI pelo ícone, em tela cheia.">
          <InstalarApp forma={formaDeInstalar} />
        </Secao>
      )}

      <Secao titulo="Perfil">
        <dl className="grid gap-4 sm:grid-cols-2">
          <Dado rotulo="Nome" valor={usuario?.nome} />
          <Dado rotulo="E-mail" valor={usuario?.email} />
        </dl>
      </Secao>

      {/* Troca por vontade própria. A obrigatória, da senha temporária, fica em /trocar-senha. */}
      <Secao titulo="Segurança" descricao="Troque a senha que você usa para entrar.">
        <div className="space-y-2 text-sm text-texto-suave">
          <p>
            Depois de salvar, os outros aparelhos conectados precisarão entrar de novo. Este
            continua conectado.
          </p>
          <p>
            Errar a senha atual várias vezes trava o login por 15 minutos, como na tela de entrar.
          </p>
        </div>
        <FormularioTrocarSenha
          senhaAtual="atual"
          mensagemSucesso="Senha alterada. Nos outros aparelhos, será preciso entrar de novo."
        />
      </Secao>
    </section>
  );
}

type PropsSecao = { titulo: string; descricao?: string; children: ReactNode };

function Secao({ titulo, descricao, children }: PropsSecao) {
  const id = useId();
  return (
    <Card como="section" aria-labelledby={id} className="space-y-4 p-5 sm:p-6">
      <div>
        <h2 id={id} className="text-lg font-bold">
          {titulo}
        </h2>
        {descricao && <p className="text-texto-suave">{descricao}</p>}
      </div>
      {children}
    </Card>
  );
}

function OcultarValores() {
  const ocultos = useValoresOcultos();
  const id = useId();
  return (
    <label className="flex min-h-11 cursor-pointer items-center gap-3">
      <input
        type="checkbox"
        checked={ocultos}
        onChange={(evento) => ocultarValores(evento.target.checked)}
        aria-labelledby={`${id}-nome`}
        aria-describedby={`${id}-dica`}
        className="size-5 shrink-0 accent-botao focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-marca"
      />
      <span>
        <span id={`${id}-nome`} className="block font-semibold">
          Ocultar valores
        </span>
        <span id={`${id}-dica`} className="block text-sm text-texto-suave">
          Esconde os números para abrir o app perto de outras pessoas.
        </span>
      </span>
    </label>
  );
}

function Dado({ rotulo, valor }: { rotulo: string; valor?: string }) {
  return (
    <div className="min-w-0">
      <dt className="text-sm text-texto-suave">{rotulo}</dt>
      <dd className="font-medium break-words">{valor}</dd>
    </div>
  );
}
