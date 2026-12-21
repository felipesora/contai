import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';

/** Sem conta, todos os blocos estariam zerados ou vazios: o convite fica no lugar deles. */
export function SemConta() {
  return (
    <Vazio>
      <p>Para ver seus saldos e o que vence nos próximos dias, comece criando uma conta.</p>
      <LinkTexto to="/contas/nova" className="mt-2 inline-block">
        Criar a primeira conta
      </LinkTexto>
    </Vazio>
  );
}
