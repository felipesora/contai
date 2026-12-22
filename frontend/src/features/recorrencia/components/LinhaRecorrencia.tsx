import type { ReactNode } from 'react';
import { IconeCategoria } from '@/components/ui/IconeCategoria';
import { LinhaDeLista } from '@/components/ui/LinhaDeLista';
import { Valor } from '@/components/ui/Valor';
import type { Recorrencia } from '@/features/recorrencia/api/recorrencias';
import { descreverQuando } from '@/features/recorrencia/lib/descricoes';
import { tomDoTipo } from '@/lib/tomDoValor';

type Props = { recorrencia: Recorrencia; detalhe?: ReactNode; acoes: ReactNode };

export function LinhaRecorrencia({ recorrencia, detalhe, acoes }: Props) {
  const { nome, tipo, valor, conta, cartao, categoria } = recorrencia;
  return (
    <LinhaDeLista
      icone={<IconeCategoria nome={categoria?.nome ?? null} />}
      titulo={nome}
      detalhe={
        <>
          <p className="first-letter:uppercase">
            {descreverQuando(recorrencia)} · {(conta ?? cartao)?.nome} ·{' '}
            {categoria?.nome ?? 'Sem categoria'}
          </p>
          {/* A encerrada não se edita: não há o que escolher */}
          {conta?.arquivada && !recorrencia.encerrada && (
            <p className="font-medium text-alerta">Conta arquivada. Escolha outra.</p>
          )}
          {cartao?.arquivado && !recorrencia.encerrada && (
            <p className="font-medium text-alerta">Cartão arquivado. Escolha outro.</p>
          )}
          {detalhe}
        </>
      }
      valor={<Valor valor={valor} tom={tomDoTipo(tipo)} comSinal />}
      acoes={acoes}
    />
  );
}
