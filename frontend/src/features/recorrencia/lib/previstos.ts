import type { Conta } from '@/api/contas';
import type { Previsto, Previstos } from '@/features/recorrencia/api/previstos';
import type { TipoMovimento } from '@/features/recorrencia/api/recorrencias';
import { nomeDoMes } from '@/features/recorrencia/lib/descricoes';
import { hojeIso, mesDaData } from '@/lib/datas';
import { lerValorDigitado } from '@/lib/dinheiro';
import { formatarData, formatarMoeda } from '@/lib/formatadores';
import { somarMeses, type Mes } from '@/lib/mes';

/**
 * Um mês pode ter dois itens da mesma recorrência (um aluguel de janeiro que caiu em 01/02 e o de
 * fevereiro): o que identifica a linha é a recorrência com o mês de referência.
 */
export function chaveDoPrevisto(previsto: Pick<Previsto, 'recorrenciaId' | 'mesReferencia'>) {
  return `${previsto.recorrenciaId}-${previsto.mesReferencia}`;
}

export function estaNaLista(previstos: Previstos | undefined, chave: string): boolean {
  if (!previstos) return false;
  return [...previstos.atrasados, ...previstos.doMes].some((p) => chaveDoPrevisto(p) === chave);
}

export function rotuloSituacao({ situacao, tipo }: Pick<Previsto, 'situacao' | 'tipo'>): string {
  switch (situacao) {
    case 'PREVISTO':
      return 'Previsto';
    case 'A_CONFIRMAR':
      return 'Hoje';
    case 'ATRASADO':
      return 'Atrasado';
    case 'CONFIRMADO':
      return tipo === 'RECEITA' ? 'Recebido' : 'Pago';
    case 'PULADO':
      return 'Pulado';
  }
}

/**
 * Confirmado não tem ação: para desfazer, a pessoa exclui o lançamento, e o previsto volta. Pulado só
 * desfaz o pulo.
 */
export function acoesDaSituacao(situacao: Previsto['situacao']): 'pendente' | 'pulado' | 'nenhuma' {
  if (situacao === 'CONFIRMADO') return 'nenhuma';
  if (situacao === 'PULADO') return 'pulado';
  return 'pendente';
}

export function textoConfirmar(tipo: TipoMovimento): string {
  return tipo === 'RECEITA' ? 'Recebi' : 'Paguei';
}

/** "referente a janeiro" quando a data cai fora do mês de referência; o ano só se for outro. */
export function referenteA({ data, mesReferencia }: Pick<Previsto, 'data' | 'mesReferencia'>) {
  if (mesDaData(data) === mesReferencia) return null;
  const [ano, mes] = mesReferencia.split('-').map(Number);
  const comAno = data.slice(0, 4) === String(ano) ? '' : ` de ${ano}`;
  return `referente a ${nomeDoMes(mes)}${comAno}`;
}

/**
 * A data prevista ou, se ela ainda não chegou, hoje: lançamento não pode ter data futura (ADR 0022).
 * Decide pela situação que veio da API, sem comparar datas no navegador.
 */
export function dataSugeridaParaConfirmar(
  previsto: Pick<Previsto, 'situacao' | 'data'>,
  hoje = hojeIso(),
) {
  return previsto.situacao === 'PREVISTO' ? hoje : previsto.data;
}

function ultimoDia(mes: Mes): string {
  const [ano, m] = mes.split('-').map(Number);
  const dia = new Date(Date.UTC(ano, m, 0)).getUTCDate();
  return `${mes}-${String(dia).padStart(2, '0')}`;
}

/** O backend aceita uma data do mês anterior ao seguinte ao de referência. */
export function limitesDoAjuste(mesReferencia: Mes): { min: string; max: string } {
  return {
    min: `${somarMeses(mesReferencia, -1)}-01`,
    max: ultimoDia(somarMeses(mesReferencia, 1)),
  };
}

export type RespostaAnterior = '' | 'sim' | 'nao';

/**
 * Para data anterior à referência da conta. Mostra o saldo e a data que a pessoa informou, para ela
 * lembrar se esse dinheiro já estava lá (ADR 0022).
 */
export function perguntaAnterior(
  tipo: TipoMovimento,
  conta: Pick<Conta, 'saldoInformado' | 'dataReferencia'>,
): string {
  const saldo = `${formatarMoeda(conta.saldoInformado)} que você informou em ${formatarData(conta.dataReferencia)}`;
  return tipo === 'RECEITA'
    ? `Esse dinheiro já estava no saldo de ${saldo}?`
    : `Esse pagamento já tinha saído do saldo de ${saldo}?`;
}

/** Com "Não", a data sugerida deixa de valer: a pergunta passa a ser quando o dinheiro de fato mudou. */
export function rotuloDaData(tipo: TipoMovimento, resposta: RespostaAnterior): string {
  if (resposta !== 'nao') return 'Data';
  return tipo === 'RECEITA' ? 'Em que dia caiu?' : 'Em que dia você pagou?';
}

export function efeitoNoSaldo(resposta: 'sim' | 'nao', valorDigitado: string): string {
  if (resposta === 'sim') return 'O saldo da conta não muda. O lançamento entra só no histórico.';
  const valor = lerValorDigitado(valorDigitado);
  return valor ? `O saldo da conta muda em ${formatarMoeda(valor)}.` : 'O saldo da conta muda.';
}
