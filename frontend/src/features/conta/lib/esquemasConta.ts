import { z } from 'zod';
import { TIPOS_CONTA } from '@/api/contas';
import { lerValorDigitado } from '@/lib/dinheiro';
import {
  dataAteHoje,
  dataDoLancamento,
  descricao,
  VALOR_INVALIDO,
  valorPositivo,
} from '@/lib/esquemasDeCampo';

const MAXIMO_TEXTO = 100;

/** Saldo pode ser zero ou negativo (cheque especial). */
const saldo = z
  .string()
  .trim()
  .min(1, { error: 'Informe quanto tem nessa conta hoje.' })
  .refine((texto) => lerValorDigitado(texto, { permitirNegativo: true }) !== null, {
    error: VALOR_INVALIDO,
  });

/** Na conta nova, vazio é zero: quem não tem nada na conta não precisa digitar 0. A API continua recebendo um valor. */
const saldoDaContaNova = z
  .string()
  .trim()
  .transform((texto) => texto || '0')
  .refine((texto) => lerValorDigitado(texto, { permitirNegativo: true }) !== null, {
    error: VALOR_INVALIDO,
  });

const textoOpcional = z
  .string()
  .trim()
  .max(MAXIMO_TEXTO, { error: `Use no máximo ${MAXIMO_TEXTO} caracteres.` });

export const esquemaNovaConta = z.object({
  nome: textoOpcional.min(1, { error: 'Informe o nome da conta.' }),
  tipo: z.enum(TIPOS_CONTA, { error: 'Escolha o tipo da conta.' }),
  instituicao: textoOpcional,
  saldoDeHoje: saldoDaContaNova,
});

export const esquemaCorrigirSaldo = z.object({ saldoDeHoje: saldo });

export const esquemaEditarConta = z.object({
  nome: textoOpcional.min(1, { error: 'Informe o nome da conta.' }),
  instituicao: textoOpcional,
});

export const esquemaNovoLancamento = z.object({
  // Vem preenchido quando o lançamento é de uma conta só; na tela Lançamentos, a pessoa escolhe.
  contaId: z.string().min(1, { error: 'Escolha a conta.' }),
  tipo: z.enum(['DESPESA', 'RECEITA']),
  valor: valorPositivo,
  data: dataDoLancamento,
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
    data: dataAteHoje,
    descricao,
    // Rádios "sim"/"não", um por conta: cada um só vale no dia da data de referência dela
    jaSaiuDaOrigem: z.enum(['sim', 'nao']),
    jaEntrouNoDestino: z.enum(['sim', 'nao']),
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
