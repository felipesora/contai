import { Link } from 'react-router-dom';
import type { Conta } from '@/api/contas';
import { Card } from '@/components/ui/Card';
import { Valor } from '@/components/ui/Valor';
import { IconeDaConta } from '@/features/conta/components/IconeDaConta';
import { ROTULOS_TIPO_CONTA } from '@/features/conta/lib/regrasConta';
import { GRADE_DE_CARDS } from '@/lib/estilos';

/** Cada conta leva ao extrato dela, com o saldo atual. */
export function ListaDeContas({ contas, rotulo }: { contas: Conta[]; rotulo: string }) {
  return (
    <ul aria-label={rotulo} className={GRADE_DE_CARDS}>
      {contas.map((conta) => (
        <li key={conta.id} className="h-full min-w-0">
          <Card
            como={Link}
            to={`/contas/${conta.id}`}
            className="flex h-full flex-col justify-between gap-5 p-5 hover:border-marca"
          >
            <div className="flex items-center gap-3">
              <IconeDaConta tipo={conta.tipo} />
              <div className="min-w-0">
                <p className="font-semibold break-words">{conta.nome}</p>
                <p className="text-sm break-words text-texto-suave">
                  {[ROTULOS_TIPO_CONTA[conta.tipo], conta.produto, conta.instituicao]
                    .filter(Boolean)
                    .join(' · ')}
                </p>
              </div>
            </div>
            <Valor valor={conta.saldoAtual} className="text-2xl font-bold" />
          </Card>
        </li>
      ))}
    </ul>
  );
}
