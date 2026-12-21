import { z } from 'zod';
import {
  FREQUENCIAS,
  TIPOS_MOVIMENTO,
  type DadosNovaRecorrencia,
} from '@/features/recorrencia/api/recorrencias';
import { lerValorDigitado, negar } from '@/lib/dinheiro';
import { valorPositivo } from '@/lib/esquemasDeCampo';
import type { Mes } from '@/lib/mes';
import { erroDoNumero, numeroEntre, regraDoFormulario, TIPOS_REGRA } from '@/lib/regraDeData';

const MAXIMO_NOME = 100;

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
    /** A receita é sempre de conta. */
    saiDe: z.enum(['CONTA', 'CARTAO']),
    // Só o do destino escolhido é conferido e enviado
    contaId: z.string(),
    cartaoId: z.string(),
    // "" é a opção "Sem categoria" do select; vira null antes de enviar
    categoriaId: z.string(),
    frequencia: z.enum(FREQUENCIAS),
    mesDoAno: z.string(),
    tipoRegra: z.enum(TIPOS_REGRA),
    numeroRegra: z.string().trim(),
    inicio: z.string().regex(/^\d{4}-\d{2}$/, { error: 'Escolha o mês de início.' }),
  })
  .superRefine((dados, contexto) => {
    if (dados.saiDe === 'CONTA' && !dados.contaId) {
      contexto.addIssue({ code: 'custom', path: ['contaId'], message: 'Escolha a conta.' });
    }
    if (dados.saiDe === 'CARTAO' && !dados.cartaoId) {
      contexto.addIssue({ code: 'custom', path: ['cartaoId'], message: 'Escolha o cartão.' });
    }
    const erroDaRegra = erroDoNumero(dados.tipoRegra, dados.numeroRegra);
    if (erroDaRegra) {
      contexto.addIssue({ code: 'custom', path: ['numeroRegra'], message: erroDaRegra });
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
    ...(form.saiDe === 'CARTAO' ? { cartaoId: form.cartaoId } : { contaId: form.contaId }),
    categoriaId: form.categoriaId || null,
    frequencia: form.frequencia,
    mesDoAno: form.frequencia === 'ANUAL' ? Number(form.mesDoAno) : null,
    regra: regraDoFormulario(form.tipoRegra, form.numeroRegra),
    inicio: form.inicio as Mes,
  };
}
