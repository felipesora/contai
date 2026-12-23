import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';

/** Todo cartão tem uma conta que paga a fatura (ADR 0027). */
export function SemConta() {
  return (
    <Vazio>
      <p>Para cadastrar um cartão, você precisa de uma conta que pague a fatura.</p>
      <LinkTexto to="/contas/nova" className="mt-2 inline-block">
        Criar a primeira conta
      </LinkTexto>
    </Vazio>
  );
}
