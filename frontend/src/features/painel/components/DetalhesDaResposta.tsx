import { Link } from 'react-router-dom';
import { AvisoReferencia } from '@/components/ui/AvisoReferencia';
import { LinkTexto } from '@/components/ui/LinkTexto';
import type { RespostaDaCompra } from '@/features/painel/api/possoComprar';
import { FormasDePagar } from '@/features/painel/components/FormasDePagar';
import { MenorSaldoPorMes } from '@/features/painel/components/MenorSaldoPorMes';
import { OQueConsiderei } from '@/features/painel/components/OQueConsiderei';
import { GRADE_DA_COMPRA } from '@/features/painel/lib/grades';
import { avisosDaCompra, conheceOGasto } from '@/features/painel/lib/textosPossoComprar';
import { LINK_PRIMARIO } from '@/lib/estilos';

type Props = {
  resposta: RespostaDaCompra;
  /** A forma de pagar que a pessoa escolheu comparar. Null enquanto ela não escolhe. */
  comparada: number | null;
  hoje: string;
  aoComparar: (parcelas: number) => void;
};

/** Tudo que vem depois da resposta principal, fora da região que o leitor de tela anuncia. */
export function DetalhesDaResposta({ resposta, comparada, hoje, aoComparar }: Props) {
  if (resposta.situacao === 'SEM_RENDA') {
    return (
      <Link to="/recorrencias/nova" className={LINK_PRIMARIO}>
        Cadastrar salário
      </Link>
    );
  }

  const { opcoes, recomendada, considerado } = resposta;
  // Uma busca nova pode trazer menos parcelas que a comparada
  const opcao = opcoes.find((o) => o.parcelas === (comparada ?? recomendada)) ?? opcoes[0];

  return (
    <>
      {avisosDaCompra(resposta).map(({ chave, texto, comLink }) => (
        <AvisoReferencia key={chave}>
          {texto}
          {comLink && (
            <>
              {' '}
              <LinkTexto to="/recorrencias" className="text-alerta!">
                Ver recorrências
              </LinkTexto>
            </>
          )}
        </AvisoReferencia>
      ))}
      <div className={GRADE_DA_COMPRA}>
        <FormasDePagar
          resposta={resposta}
          selecionada={opcao.parcelas}
          hoje={hoje}
          aoSelecionar={aoComparar}
        />
        <div className="min-w-0 space-y-5">
          <MenorSaldoPorMes
            opcao={opcao}
            temOutras={opcoes.length > 1}
            comGasto={conheceOGasto(resposta)}
          />
          <OQueConsiderei considerado={considerado} />
        </div>
      </div>
      <p className="text-sm text-texto-suave">
        É uma estimativa com base no que está cadastrado, e não uma consultoria financeira. A
        decisão é sua.
      </p>
    </>
  );
}
