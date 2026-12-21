import type { UseFormRegisterReturn } from 'react-hook-form';
import { Campo } from '@/components/form/Campo';
import { GrupoOpcoes } from '@/components/form/GrupoOpcoes';
import type { TipoRegra } from '@/lib/regraDeData';

const OPCOES_REGRA = [
  { valor: 'DIA_FIXO', rotulo: 'Todo dia …' },
  { valor: 'DIA_UTIL', rotulo: 'No …º dia útil' },
  { valor: 'ULTIMO_DIA', rotulo: 'Último dia do mês' },
] as const;

type Props = {
  legenda: string;
  /** O tipo escolhido agora: decide qual campo de número aparece. */
  tipo: TipoRegra;
  registroTipo: UseFormRegisterReturn;
  registroNumero: UseFormRegisterReturn;
  erro?: string;
  /** Com duas regras na mesma tela, cada campo precisa de um nome próprio. */
  rotuloDiaFixo?: string;
  rotuloDiaUtil?: string;
  /** O número digitado agora: o aviso do mês mais curto só aparece quando ele importa. */
  numero: string;
  /** Uma linha abaixo do campo, se a tela precisar; o cartão não usa, porque a prévia da fatura já explica. */
  explicacao?: string;
};

/** Fevereiro tem 28 dias: só do 29 em diante algum mês não tem o dia escolhido. */
const MAIOR_DIA_DE_TODO_MES = 28;

/** Em que dia do mês algo cai: dia fixo, dia útil ou último dia (ADR 0025). */
export function CamposRegra({
  legenda,
  tipo,
  registroTipo,
  registroNumero,
  erro,
  rotuloDiaFixo = 'Dia do mês',
  rotuloDiaUtil = 'Qual dia útil',
  numero,
  explicacao,
}: Props) {
  const mesMaisCurto = Number(numero) > MAIOR_DIA_DE_TODO_MES;
  return (
    <>
      <GrupoOpcoes legenda={legenda} opcoes={[...OPCOES_REGRA]} registro={registroTipo} />
      {tipo === 'DIA_FIXO' && (
        <Campo
          rotulo={rotuloDiaFixo}
          inputMode="numeric"
          placeholder="Ex.: 10"
          dica={mesMaisCurto ? 'Em mês mais curto, cai no último dia.' : undefined}
          erro={erro}
          {...registroNumero}
        />
      )}
      {tipo === 'DIA_UTIL' && (
        <Campo
          rotulo={rotuloDiaUtil}
          inputMode="numeric"
          placeholder="Ex.: 5"
          erro={erro}
          {...registroNumero}
        />
      )}
      {explicacao && (
        <p role="note" className="text-sm text-texto-suave">
          {explicacao}
        </p>
      )}
    </>
  );
}
