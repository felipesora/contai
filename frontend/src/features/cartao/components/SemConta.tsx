import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';

/** Todo cartão tem uma conta que paga a fatura (ADR 0027). `soInvestimento`: há contas, mas nenhuma que sirva. */
export function SemConta({ soInvestimento }: { soInvestimento: boolean }) {
  return (
    <Vazio>
      <p>
        Para cadastrar um cartão, você precisa de uma conta que pague a fatura.
        {soInvestimento && ' Conta de investimento não serve.'}
      </p>
      <LinkTexto to="/contas/nova" className="mt-2 inline-block">
        {soInvestimento ? 'Criar outra conta' : 'Criar a primeira conta'}
      </LinkTexto>
    </Vazio>
  );
}
