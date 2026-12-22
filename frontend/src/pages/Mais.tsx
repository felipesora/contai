import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { ITENS_DO_MAIS, type ItemMenu } from '@/components/layout/itensDoMenu';
import { CabecalhoTela } from '@/components/ui/CabecalhoTela';
import { Card } from '@/components/ui/Card';
import { COLUNA_CENTRAL } from '@/lib/estilos';

type Props = { itensExtras: ItemMenu[]; sair: ReactNode };

/** O que não cabe na barra do celular. É uma tela, e não um painel, para o Voltar do aparelho funcionar. */
export function Mais({ itensExtras, sair }: Props) {
  return (
    <section className={COLUNA_CENTRAL}>
      <CabecalhoTela titulo="Mais" subtitulo="Outras telas do ContAI" />
      <Card como="ul" aria-label="Outras telas" className="divide-y divide-borda overflow-hidden">
        {[...ITENS_DO_MAIS, ...itensExtras].map(({ para, rotulo, Icone }) => (
          <li key={para}>
            <Link
              to={para}
              className="flex min-h-14 items-center gap-3 px-4 font-semibold hover:bg-fundo focus-visible:-outline-offset-2"
            >
              <span className="text-marca">
                <Icone />
              </span>
              {rotulo}
            </Link>
          </li>
        ))}
      </Card>
      {sair}
    </section>
  );
}
