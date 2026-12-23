import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';

/** Toda recorrência é de uma conta comum (ADR 0030). `soInvestimento`: há contas, mas nenhuma que sirva. */
export function SemConta({ soInvestimento }: { soInvestimento: boolean }) {
  return (
    <Vazio>
      <p>
        Para cadastrar uma recorrência, você precisa de uma conta.
        {soInvestimento && ' Conta de investimento não serve.'}
      </p>
      <LinkTexto to="/contas/nova" className="mt-2 inline-block">
        {soInvestimento ? 'Criar outra conta' : 'Criar a primeira conta'}
      </LinkTexto>
    </Vazio>
  );
}
