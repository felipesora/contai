import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';

/** `soInvestimento`: há contas, mas nenhuma de onde o dinheiro possa sair (ADR 0030). */
export function SemContaDeOrigem({ soInvestimento }: { soInvestimento: boolean }) {
  return (
    <Vazio>
      <p>
        Para aplicar agora, você precisa de uma conta de onde o dinheiro sai.
        {soInvestimento && ' Conta de investimento não serve.'}
      </p>
      <LinkTexto to="/contas/nova" className="mt-2 inline-block">
        {soInvestimento ? 'Criar outra conta' : 'Criar a primeira conta'}
      </LinkTexto>
    </Vazio>
  );
}
