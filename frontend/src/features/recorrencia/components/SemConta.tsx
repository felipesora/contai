import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';

/** Toda recorrência é de uma conta (ADR 0026): sem nenhuma, o convite é criar a primeira. */
export function SemConta() {
  return (
    <Vazio>
      <p>Para cadastrar uma recorrência, você precisa de uma conta.</p>
      <LinkTexto to="/contas/nova" className="mt-2 inline-block">
        Criar a primeira conta
      </LinkTexto>
    </Vazio>
  );
}
