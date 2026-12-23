import type { Conta } from '@/api/contas';
import { LinkTexto } from '@/components/ui/LinkTexto';
import { Vazio } from '@/components/ui/Vazio';

/** Para quem abre pelo endereço o formulário de receita ou despesa de uma conta de investimento (ADR 0030). */
export function SoAplicacaoOuResgate({ conta }: { conta: Conta }) {
  return (
    <Vazio>
      <p>
        A conta {conta.nome} é de investimento e não recebe receita nem despesa. Para aplicar ou
        resgatar, use uma transferência.
      </p>
      <LinkTexto to={`/contas/${conta.id}`} className="mt-2 inline-block">
        Voltar ao extrato
      </LinkTexto>
    </Vazio>
  );
}
