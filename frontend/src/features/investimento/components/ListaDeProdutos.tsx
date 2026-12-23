import { Link } from 'react-router-dom';
import { BlocoDeIcone } from '@/components/ui/BlocoDeIcone';
import { Card } from '@/components/ui/Card';
import type { Investimento } from '@/features/investimento/api/investimentos';
import { NumerosDoProduto } from '@/features/investimento/components/NumerosDoProduto';
import { tipoEInstituicao } from '@/features/investimento/lib/textosInvestimento';
import { GRADE_DE_CARDS } from '@/lib/estilos';

export function ListaDeProdutos({
  produtos,
  rotulo,
}: {
  produtos: Investimento[];
  rotulo: string;
}) {
  return (
    <ul aria-label={rotulo} className={GRADE_DE_CARDS}>
      {produtos.map((produto) => (
        <li key={produto.id} className="h-full min-w-0">
          <Card
            como={Link}
            to={`/investimentos/${produto.id}`}
            className="flex h-full flex-col gap-5 p-5 hover:border-marca"
          >
            <div className="flex items-center gap-3">
              <BlocoDeIcone d="M4 17l5-5 4 3 7-8M15 7h5v5" cor="bg-cat-rendimentos" />
              <div className="min-w-0">
                <p className="font-semibold break-words">{produto.nome}</p>
                <p className="text-sm break-words text-texto-suave">{tipoEInstituicao(produto)}</p>
              </div>
            </div>
            <NumerosDoProduto produto={produto} />
          </Card>
        </li>
      ))}
    </ul>
  );
}
