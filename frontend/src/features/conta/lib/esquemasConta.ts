import { z } from 'zod';
import { TIPOS_CONTA } from '@/features/conta/api/contas';
import { hojeIso } from '@/lib/datas';
import { lerValorDigitado } from '@/lib/dinheiro';

const MAXIMO_TEXTO = 100;
const MAXIMO_DESCRICAO = 255;

const VALOR_INVALIDO = 'Informe um valor como 4.100,00.';

/** Valor digitado em reais; a conversão para o formato da API fica com {@link lerValorDigitado}. */
const valorPositivo = z
  .string()
  .trim()
  .min(1, { error: 'Informe o valor.' })
  .refine((texto) => lerValorDigitado(texto) !== null, { error: VALOR_INVALIDO })
  .refine((texto) => lerValorDigitado(texto) !== '0.00', {
    error: 'O valor precisa ser maior que zero.',
  });

/** Saldo pode ser zero ou negativo (cheque especial). */
const saldo = z
  .string()
  .trim()
  .min(1, { error: 'Informe quanto tem nessa conta hoje.' })
  .refine((texto) => lerValorDigitado(texto, { permitirNegativo: true }) !== null, {
    error: VALOR_INVALIDO,
  });

const textoOpcional = z
  .string()
  .trim()
  .max(MAXIMO_TEXTO, { error: `Use no máximo ${MAXIMO_TEXTO} caracteres.` });

const descricao = z
  .string()
  .trim()
  .max(MAXIMO_DESCRICAO, { error: `Use no máximo ${MAXIMO_DESCRICAO} caracteres.` });

export const DATA_FUTURA = 'A data não pode ser depois de hoje.';

/**
 * Todo lançamento já aconteceu (ADR 0022): o previsto vem das recorrências. O backend recusa do mesmo jeito;
 * aqui o erro aparece antes de enviar. "Hoje" é lido na hora de validar, para valer depois da meia-noite.
 */
const data = z
  .string()
  .regex(/^\d{4}-\d{2}-\d{2}$/, { error: 'Informe a data.' })
  .refine((iso) => iso <= hojeIso(), { error: DATA_FUTURA });

export const esquemaNovaConta = z
  .object({
    nome: textoOpcional.min(1, { error: 'Informe o nome da conta.' }),
    tipo: z.enum(TIPOS_CONTA, { error: 'Escolha o tipo da conta.' }),
    instituicao: textoOpcional,
    produto: textoOpcional,
    saldoDeHoje: saldo,
  })
  .refine((dados) => dados.tipo !== 'INVESTIMENTO' || dados.produto.length > 0, {
    error: 'Informe o produto do investimento (CDB, Tesouro, ações...).',
    path: ['produto'],
  });

export const esquemaCorrigirSaldo = z.object({ saldoDeHoje: saldo });

/** O tipo vem da conta, só para a regra do produto: ele não muda e não é enviado. */
export const esquemaEditarConta = z
  .object({
    nome: textoOpcional.min(1, { error: 'Informe o nome da conta.' }),
    tipo: z.enum(TIPOS_CONTA),
    instituicao: textoOpcional,
    produto: textoOpcional,
  })
  .refine((dados) => dados.tipo !== 'INVESTIMENTO' || dados.produto.length > 0, {
    error: 'Informe o produto do investimento (CDB, Tesouro, ações...).',
    path: ['produto'],
  });

export const esquemaNovoLancamento = z.object({
  // Vem preenchido quando o lançamento é de uma conta só; na tela Lançamentos, a pessoa escolhe.
  contaId: z.string().min(1, { error: 'Escolha a conta.' }),
  tipo: z.enum(['DESPESA', 'RECEITA']),
  valor: valorPositivo,
  data,
  descricao,
  // "" é a opção "Sem categoria" do select; vira null antes de enviar.
  categoriaId: z.string(),
  // Rádio "sim"/"não": só vale no dia da data de referência.
  jaEstavaNoSaldo: z.enum(['sim', 'nao']),
});

export const esquemaNovaTransferencia = z
  .object({
    contaOrigemId: z.string().min(1, { error: 'Escolha a conta de origem.' }),
    contaDestinoId: z.string().min(1, { error: 'Escolha a conta de destino.' }),
    valor: valorPositivo,
    data,
    descricao,
  })
  .refine((dados) => dados.contaOrigemId !== dados.contaDestinoId, {
    error: 'Escolha uma conta de destino diferente da origem.',
    path: ['contaDestinoId'],
  });

export type FormNovaConta = z.infer<typeof esquemaNovaConta>;
export type FormCorrigirSaldo = z.infer<typeof esquemaCorrigirSaldo>;
export type FormEditarConta = z.infer<typeof esquemaEditarConta>;
export type FormNovoLancamento = z.infer<typeof esquemaNovoLancamento>;
export type FormNovaTransferencia = z.infer<typeof esquemaNovaTransferencia>;
