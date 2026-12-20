import { z } from 'zod';
import type { Conta } from '@/api/contas';
import { lerValorDigitado } from '@/lib/dinheiro';
import { dataAteHoje, valorPositivo } from '@/lib/esquemasDeCampo';
import { formatarData, formatarMoeda } from '@/lib/formatadores';

type Tipo = 'RECEITA' | 'DESPESA';

/** Datas ISO se comparam como texto. */
export type DataMinima = { data: string; mensagem: string };

/**
 * Confirmar um previsto ou pagar uma fatura cria um lançamento numa conta, numa data que pode ser de antes do saldo
 * que a pessoa informou. Aí só ela sabe se o valor já estava nesse saldo (ADR 0022). Recebe a data de referência da
 * conta escolhida, que muda quando a pessoa troca a conta, e a primeira data aceita, se houver.
 */
export function esquemaMovimento(dataReferencia?: string, minimo?: DataMinima) {
  return z
    .object({
      valor: valorPositivo,
      data: dataAteHoje,
      contaId: z.string().min(1, { error: 'Escolha a conta.' }),
      // Data anterior à referência: o valor já estava no saldo informado? Começa sem resposta
      jaEstavaAntes: z.enum(['', 'sim', 'nao']),
      // Rádio "sim"/"não": só vale no dia da data de referência da conta
      jaEstavaNoSaldo: z.enum(['sim', 'nao']),
    })
    .superRefine((form, ctx) => {
      if (minimo && form.data < minimo.data) {
        ctx.addIssue({ code: 'custom', path: ['data'], message: minimo.mensagem });
      }
      if (!dataReferencia || form.data >= dataReferencia) return;
      if (form.jaEstavaAntes === '') {
        ctx.addIssue({
          code: 'custom',
          path: ['jaEstavaAntes'],
          message: 'Responda se esse valor já estava no saldo.',
        });
      }
      // "Não" quer dizer que o dinheiro entrou ou saiu depois do saldo informado: a data precisa mostrar isso
      if (form.jaEstavaAntes === 'nao') {
        ctx.addIssue({
          code: 'custom',
          path: ['data'],
          message: `Se não estava no saldo, a data precisa ser de ${formatarData(dataReferencia)} em diante.`,
        });
      }
    });
}

export type FormMovimento = z.infer<ReturnType<typeof esquemaMovimento>>;

export type RespostaAnterior = '' | 'sim' | 'nao';

/**
 * Para data anterior à referência da conta. Mostra o saldo e a data que a pessoa informou, para ela
 * lembrar se esse dinheiro já estava lá (ADR 0022).
 */
export function perguntaAnterior(
  tipo: Tipo,
  conta: Pick<Conta, 'saldoInformado' | 'dataReferencia'>,
): string {
  const saldo = `${formatarMoeda(conta.saldoInformado)} que você informou em ${formatarData(conta.dataReferencia)}`;
  return tipo === 'RECEITA'
    ? `Esse dinheiro já estava no saldo de ${saldo}?`
    : `Esse pagamento já tinha saído do saldo de ${saldo}?`;
}

/** Com "Não", a data sugerida deixa de valer: a pergunta passa a ser quando o dinheiro de fato mudou. */
export function rotuloDaData(tipo: Tipo, resposta: RespostaAnterior): string {
  if (resposta !== 'nao') return 'Data';
  return tipo === 'RECEITA' ? 'Em que dia caiu?' : 'Em que dia você pagou?';
}

export function efeitoNoSaldo(resposta: 'sim' | 'nao', valorDigitado: string): string {
  if (resposta === 'sim') return 'O saldo da conta não muda. O lançamento entra só no histórico.';
  const valor = lerValorDigitado(valorDigitado);
  return valor ? `O saldo da conta muda em ${formatarMoeda(valor)}.` : 'O saldo da conta muda.';
}
