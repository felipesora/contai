import { formatarData } from '@/lib/formatadores';

const FIM_DE_SEMANA: Record<number, string> = { 0: 'domingo', 6: 'sábado' };

/**
 * Por que a regra tirou a data do dia dela: fim de semana ou, nos outros dias, feriado bancário (ADR 0025).
 * Recebe o dia da regra, antes de mover, e devolve por exemplo "10/01/2027 é domingo".
 */
export function motivoDaDataMovida(dataDaRegra: string): string {
  // getUTCDay: "2027-01-10" é meia-noite em UTC; no fuso do Brasil viraria sábado
  const diaDaSemana = new Date(dataDaRegra).getUTCDay();
  return `${formatarData(dataDaRegra)} é ${FIM_DE_SEMANA[diaDaSemana] ?? 'feriado'}`;
}
