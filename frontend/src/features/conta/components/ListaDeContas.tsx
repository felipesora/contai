import { Link } from 'react-router-dom';
import type { Conta } from '@/features/conta/api/contas';
import { Valor } from '@/features/conta/components/Valor';
import { ROTULOS_TIPO_CONTA } from '@/features/conta/lib/regrasConta';

/** Cada conta leva ao extrato dela, com o saldo atual ao lado. */
export function ListaDeContas({ contas, rotulo }: { contas: Conta[]; rotulo: string }) {
  return (
    <ul aria-label={rotulo} className="space-y-3">
      {contas.map((conta) => (
        <li key={conta.id}>
          <Link
            to={`/contas/${conta.id}`}
            className="flex items-center justify-between gap-4 rounded-2xl border border-borda bg-superficie p-4 hover:border-marca"
          >
            <div className="min-w-0">
              <p className="font-semibold">{conta.nome}</p>
              <p className="text-sm text-texto-suave">
                {[ROTULOS_TIPO_CONTA[conta.tipo], conta.produto, conta.instituicao]
                  .filter(Boolean)
                  .join(' · ')}
              </p>
            </div>
            <Valor valor={conta.saldoAtual} className="font-semibold" />
          </Link>
        </li>
      ))}
    </ul>
  );
}
