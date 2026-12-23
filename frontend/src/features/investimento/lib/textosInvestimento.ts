import type { Investimento } from '@/features/investimento/api/investimentos';
import { diasEntre } from '@/lib/datas';
import { paraCentavos } from '@/lib/dinheiro';
import { formatarData } from '@/lib/formatadores';

/** Depois disso, o valor já pode estar longe do que o banco mostra. */
const DIAS_ATE_DESATUALIZAR = 30;

/** "CDB · Nubank" */
export const tipoEInstituicao = ({
  tipo,
  instituicao,
}: Pick<Investimento, 'tipo' | 'instituicao'>) => [tipo, instituicao].filter(Boolean).join(' · ');

function haQuantoTempo(data: string, hoje: string): string {
  const dias = diasEntre(data, hoje);
  if (dias <= 0) return 'hoje';
  return dias === 1 ? 'ontem' : `há ${dias} dias`;
}

/** "Atualizado em 20/12/2026, há 3 dias" */
export function quandoAtualizou(atualizadoEm: string | null, hoje: string): string {
  if (atualizadoEm === null) return 'Valor ainda não atualizado';
  return `Atualizado em ${formatarData(atualizadoEm)}, ${haQuantoTempo(atualizadoEm, hoje)}`;
}

/** Zerado (resgatado por inteiro) não tem o que atualizar, e o arquivado não aceita atualização. */
export function estaDesatualizado(
  {
    atualizadoEm,
    valorAtual,
    arquivado,
  }: Pick<Investimento, 'atualizadoEm' | 'valorAtual' | 'arquivado'>,
  hoje: string,
): boolean {
  return (
    !arquivado &&
    atualizadoEm !== null &&
    diasEntre(atualizadoEm, hoje) > DIAS_ATE_DESATUALIZAR &&
    paraCentavos(valorAtual) !== 0n
  );
}
