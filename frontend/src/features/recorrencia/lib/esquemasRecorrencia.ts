import { z } from 'zod';
import {
  FREQUENCIAS,
  TIPOS_MOVIMENTO,
  TIPOS_REGRA,
  type DadosNovaRecorrencia,
} from '@/features/recorrencia/api/recorrencias';
import { lerValorDigitado, negar } from '@/lib/dinheiro';
import { valorPositivo } from '@/lib/esquemasDeCampo';
import type { Mes } from '@/lib/mes';

const MAXIMO_NOME = 100;
// Mesmos limites da RegraDeData do backend (ADR 0025)
export const MAIOR_DIA_FIXO = 31;
export const MAIOR_DIA_UTIL = 15;

export const numeroEntre = (texto: string, maior: number) =>
  /^\d{1,2}$/.test(texto) && Number(texto) >= 1 && Number(texto) <= maior;

/**
 * Os selects e rádios devolvem texto: o mês do ano e o número da regra viram número só no envio. Na edição,
 * tipo, frequência, mês do ano e início vêm da recorrência e não são enviados.
 */
export const esquemaRecorrencia = z
  .object({
    tipo: z.enum(TIPOS_MOVIMENTO),
    nome: z
      .string()
      .trim()
      .min(1, { error: 'Informe o nome.' })
      .max(MAXIMO_NOME, { error: `Use no máximo ${MAXIMO_NOME} caracteres.` }),
    valor: valorPositivo,
    contaId: z.string().min(1, { error: 'Escolha a conta.' }),
    // "" é a opção "Sem categoria" do select; vira null antes de enviar
    categoriaId: z.string(),
    frequencia: z.enum(FREQUENCIAS),
    mesDoAno: z.string(),
    tipoRegra: z.enum(TIPOS_REGRA),
    numeroRegra: z.string().trim(),
    inicio: z.string().regex(/^\d{4}-\d{2}$/, { error: 'Escolha o mês de início.' }),
  })
  .superRefine((dados, contexto) => {
    if (dados.tipoRegra === 'DIA_FIXO' && !numeroEntre(dados.numeroRegra, MAIOR_DIA_FIXO)) {
      contexto.addIssue({
        code: 'custom',
        path: ['numeroRegra'],
        message: `Informe um dia de 1 a ${MAIOR_DIA_FIXO}.`,
      });
    }
    if (dados.tipoRegra === 'DIA_UTIL' && !numeroEntre(dados.numeroRegra, MAIOR_DIA_UTIL)) {
      contexto.addIssue({
        code: 'custom',
        path: ['numeroRegra'],
        message: `Informe um dia útil de 1 a ${MAIOR_DIA_UTIL}.`,
      });
    }
    if (dados.frequencia === 'ANUAL' && !numeroEntre(dados.mesDoAno, 12)) {
      contexto.addIssue({ code: 'custom', path: ['mesDoAno'], message: 'Escolha o mês do ano.' });
    }
  });

export type FormRecorrencia = z.infer<typeof esquemaRecorrencia>;

/** O formulário já validado, como a API recebe: valor com o sinal do tipo (ADR 0022). */
export function paraDadosDaApi(form: FormRecorrencia): DadosNovaRecorrencia {
  const valor = lerValorDigitado(form.valor)!;
  return {
    nome: form.nome,
    tipo: form.tipo,
    valor: form.tipo === 'DESPESA' ? negar(valor) : valor,
    contaId: form.contaId,
    categoriaId: form.categoriaId || null,
    frequencia: form.frequencia,
    mesDoAno: form.frequencia === 'ANUAL' ? Number(form.mesDoAno) : null,
    regra: {
      tipo: form.tipoRegra,
      numero: form.tipoRegra === 'ULTIMO_DIA' ? null : Number(form.numeroRegra),
    },
    inicio: form.inicio as Mes,
  };
}
