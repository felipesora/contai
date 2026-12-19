import type { PrimeiraData } from '@/features/recorrencia/api/recorrencias';
import {
  MAIOR_DIA_FIXO,
  MAIOR_DIA_UTIL,
  numeroEntre,
  type FormRecorrencia,
} from '@/features/recorrencia/lib/esquemasRecorrencia';
import { formatarData } from '@/lib/formatadores';
import { formatarMes, somarMeses, type Mes } from '@/lib/mes';

type CamposDaRegra = Pick<
  FormRecorrencia,
  'tipo' | 'frequencia' | 'mesDoAno' | 'tipoRegra' | 'numeroRegra' | 'inicio'
>;

/**
 * Null enquanto a regra está incompleta ou fora do limite: aí não há busca, e digitar o dia não gera uma busca por
 * tecla inválida.
 */
export function parametrosDaPrimeiraData(form: CamposDaRegra): Record<string, string> | null {
  const numero = form.numeroRegra.trim();
  if (form.tipoRegra === 'DIA_FIXO' && !numeroEntre(numero, MAIOR_DIA_FIXO)) return null;
  if (form.tipoRegra === 'DIA_UTIL' && !numeroEntre(numero, MAIOR_DIA_UTIL)) return null;
  if (form.frequencia === 'ANUAL' && !numeroEntre(form.mesDoAno, 12)) return null;
  if (!/^\d{4}-\d{2}$/.test(form.inicio)) return null;

  return {
    tipo: form.tipo,
    frequencia: form.frequencia,
    ...(form.frequencia === 'ANUAL' && { mesDoAno: String(Number(form.mesDoAno)) }),
    regraTipo: form.tipoRegra,
    ...(form.tipoRegra !== 'ULTIMO_DIA' && { regraNumero: String(Number(numero)) }),
    inicio: form.inicio,
  };
}

/** O mês depois da primeira ocorrência: começar nele deixa de criar o atrasado. */
export function inicioSugerido(primeira: PrimeiraData): Mes {
  return somarMeses(primeira.mesReferencia, 1);
}

export function textoDaPrimeiraData(primeira: PrimeiraData): string {
  const data = formatarData(primeira.data);
  if (!primeira.jaPassou) return `A primeira cai em ${data}.`;
  return `A primeira seria em ${data}, que já passou, e vai aparecer como atrasada. Se você já lançou esse valor, comece em ${formatarMes(inicioSugerido(primeira))}.`;
}
