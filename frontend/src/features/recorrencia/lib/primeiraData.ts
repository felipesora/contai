import type { PrimeiraData } from '@/features/recorrencia/api/recorrencias';
import type { FormRecorrencia } from '@/features/recorrencia/lib/esquemasRecorrencia';
import { formatarData } from '@/lib/formatadores';
import { formatarMes, somarMeses, type Mes } from '@/lib/mes';
import { erroDoNumero, numeroEntre } from '@/lib/regraDeData';

type CamposDaRegra = Pick<
  FormRecorrencia,
  'tipo' | 'saiDe' | 'frequencia' | 'mesDoAno' | 'tipoRegra' | 'numeroRegra' | 'inicio'
>;

/**
 * Null enquanto a regra está incompleta ou fora do limite: aí não há busca, e digitar o dia não gera uma busca por
 * tecla inválida.
 */
export function parametrosDaPrimeiraData(form: CamposDaRegra): Record<string, string> | null {
  const numero = form.numeroRegra.trim();
  if (erroDoNumero(form.tipoRegra, numero)) return null;
  if (form.frequencia === 'ANUAL' && !numeroEntre(form.mesDoAno, 12)) return null;
  if (!/^\d{4}-\d{2}$/.test(form.inicio)) return null;

  return {
    tipo: form.tipo,
    frequencia: form.frequencia,
    ...(form.frequencia === 'ANUAL' && { mesDoAno: String(Number(form.mesDoAno)) }),
    regraTipo: form.tipoRegra,
    ...(form.tipoRegra !== 'ULTIMO_DIA' && { regraNumero: String(Number(numero)) }),
    inicio: form.inicio,
    // No cartão, a data não passa para dia de banco
    ...(form.saiDe === 'CARTAO' && { noCartao: 'true' }),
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
