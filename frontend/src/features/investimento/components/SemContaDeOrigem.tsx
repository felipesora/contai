import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';

export function SemContaDeOrigem() {
  return (
    <Vazio>
      <p>Para aplicar agora, você precisa de uma conta de onde o dinheiro sai.</p>
      <LinkTexto to="/contas/nova" className="mt-2 inline-block">
        Criar a primeira conta
      </LinkTexto>
    </Vazio>
  );
}
