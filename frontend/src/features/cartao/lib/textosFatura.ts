import type { FaturaResumida } from '@/api/cartoes';
import type {
  CompraEmAndamento,
  DadosNovaCompra,
  Fatura,
  ItemDaFatura,
  Parcelada,
} from '@/features/cartao/api/faturas';
import type { OQueFalta } from '@/features/cartao/lib/esquemasParcelada';
import { dividirEmParcelas, ehNegativo, negar, paraCentavos, type ValorApi } from '@/lib/dinheiro';
import { formatarData, formatarMoeda } from '@/lib/formatadores';
import { formatarMes, nomeDoMesDe, somarMeses, type Mes } from '@/lib/mes';
import { numeroDaParcela } from '@/lib/parcela';
import { valoresOcultos } from '@/lib/valoresOcultos';

export function rotuloDaSituacao({ situacao, pagamento }: Pick<Fatura, 'situacao' | 'pagamento'>) {
  switch (situacao) {
    case 'FUTURA':
      return 'Futura';
    case 'ABERTA':
      return 'Aberta';
    case 'FECHADA':
      return 'Fechada, esperando pagamento';
    case 'ATRASADA':
      return 'Atrasada';
    case 'PAGA':
      return pagamento ? `Paga em ${formatarData(pagamento.data)}` : 'Paga';
    case 'SEM_COBRANCA':
      return 'Nada a pagar';
  }
}

export function tituloDoItem({ tipo, descricao }: Pick<ItemDaFatura, 'tipo' | 'descricao'>) {
  return descricao ?? (tipo === 'ESTORNO' ? 'Estorno' : 'Compra');
}

export function ultimaFatura({
  primeiraFatura,
  parcelas,
}: Pick<ItemDaFatura, 'primeiraFatura' | 'parcelas'>): Mes {
  return somarMeses(primeiraFatura, parcelas - 1);
}

/** Com uma parcela em fatura paga, ou quitada junto com uma paga, a compra inteira não muda mais: o backend recusa. */
export function temParcelaPaga(
  item: Pick<ItemDaFatura, 'primeiraFatura' | 'parcelas'>,
  faturas: Pick<FaturaResumida, 'mesReferencia' | 'situacao' | 'quitadaNaFatura'>[],
): boolean {
  const ultima = ultimaFatura(item);
  return faturas.some(
    (f) =>
      (f.situacao === 'PAGA' || f.quitadaNaFatura !== null) &&
      f.mesReferencia >= item.primeiraFatura &&
      f.mesReferencia <= ultima,
  );
}

/** Lembra quanto foi a compra ao estornar: a fatura só mostra a parcela. Da em andamento, o app só tem o que faltava. */
export function dicaDoEstorno({
  valor,
  parcelas,
  parcelasAnteriores,
}: {
  valor: ValorApi;
  parcelas: number;
  parcelasAnteriores: number;
}): string {
  const total = formatarMoeda(ehNegativo(valor) ? negar(valor) : valor);
  if (parcelasAnteriores > 0) {
    return `${parcelas === 1 ? 'Faltava' : 'Faltavam'} ${total}, em ${quantasParcelas(parcelas)}.`;
  }
  return `A compra foi de ${total}${parcelas === 1 ? '' : `, em ${parcelas} parcelas`}.`;
}

/** Para onde vai ou de onde veio o crédito. Null quando ele não explica nada nesta fatura. */
export function avisoDoCredito({
  situacao,
  total,
  creditoAnterior,
  quitadaNaFatura,
}: Pick<Fatura, 'situacao' | 'total' | 'creditoAnterior' | 'quitadaNaFatura'>): string | null {
  const frases: string[] = [];
  const aFavor = !ehNegativo(total) && total !== '0.00';
  // Com crédito e total menor que ele, havia compras a cobrar, e o crédito pagou todas
  const coberta =
    situacao === 'SEM_COBRANCA' && paraCentavos(total) < paraCentavos(creditoAnterior);
  if (coberta) frases.push('O crédito da fatura anterior cobriu esta.');
  // Dizer que sobrou é dizer que o total está a favor, o que some com os valores ocultos (ver textoDoTotal)
  if (aFavor && quitadaNaFatura === null && !valoresOcultos()) {
    frases.push('Esse valor abate a próxima fatura.');
  }
  return frases.length > 0 ? frases.join(' ') : null;
}

/** Ao editar. Não diz "pagas": a última delas pode ser a da fatura atual, somada no valor inicial. */
export function avisoDasAnteriores(anteriores: number): string {
  const antes =
    anteriores === 1 ? 'A parcela anterior não conta' : `As ${anteriores} anteriores não contam`;
  return `Esta compra foi cadastrada em andamento: o valor e as parcelas são só do que faltava. ${antes} aqui.`;
}

/** Null à vista. */
export function avisoDasParcelas(
  item: Pick<ItemDaFatura, 'primeiraFatura' | 'parcelas'>,
): string | null {
  if (item.parcelas === 1) return null;
  const primeira = formatarMes(item.primeiraFatura);
  const ultima = formatarMes(ultimaFatura(item));
  return `As ${item.parcelas} parcelas saem, das faturas de ${primeira} a ${ultima}.`;
}

/** "3 parcelas de R$ 100,00" ou "1 de R$ 33,34 e 2 de R$ 33,33": a sobra vai na primeira, como no backend. */
export function textoDasParcelas(valor: ValorApi, parcelas: number): string {
  const { primeira, demais } = dividirEmParcelas(valor, parcelas);
  if (primeira === demais) return `${parcelas} parcelas de ${formatarMoeda(demais)}`;
  return `1 de ${formatarMoeda(primeira)} e ${parcelas - 1} de ${formatarMoeda(demais)}`;
}

/** "nas faturas de fevereiro a maio de 2027"; o ano da primeira só aparece se for outro. */
function ondeCaem(primeira: Mes, parcelas: number): string {
  if (parcelas === 1) return `na fatura de ${formatarMes(primeira)}`;
  const ultima = ultimaFatura({ primeiraFatura: primeira, parcelas });
  const mesmoAno = primeira.slice(0, 4) === ultima.slice(0, 4);
  const inicio = mesmoAno ? nomeDoMesDe(primeira) : formatarMes(primeira);
  return `nas faturas de ${inicio} a ${formatarMes(ultima)}`;
}

/**
 * "Faltam 2 de 3 parcelas · próxima na fatura de janeiro, R$ 200,00". Sem anteriores, só "Faltam 2 parcelas": nas
 * compras cadastradas antes de o app guardar o número original, ele não bateria com o do banco.
 */
export function textoDoQueFalta({
  parcelas,
  parcelasAnteriores,
  parcelasRestantes: faltam,
  proximaFatura,
  valorDaProximaParcela,
}: Pick<
  Parcelada,
  | 'parcelas'
  | 'parcelasAnteriores'
  | 'parcelasRestantes'
  | 'proximaFatura'
  | 'valorDaProximaParcela'
>): string {
  const onde = `na fatura de ${nomeDoMesDe(proximaFatura)}, ${formatarMoeda(negar(valorDaProximaParcela))}`;
  const quantas =
    parcelasAnteriores > 0
      ? `${faltam} de ${parcelas + parcelasAnteriores} parcelas`
      : quantasParcelas(faltam);
  return faltam === 1 ? `Falta ${quantas} · ${onde}` : `Faltam ${quantas} · próxima ${onde}`;
}

export const textoDeNadaACriar = (atual: Mes) =>
  `Não falta nenhuma parcela: a última já está na fatura de ${nomeDoMesDe(atual)}.`;

/** O que vai ser criado, antes de salvar. Os valores são positivos. */
export function resumoDaParcelada(
  { faltam, primeira, demais, total }: OQueFalta,
  primeiraFatura: Mes,
): string {
  const valores =
    primeira === demais
      ? `Cada parcela: ${formatarMoeda(demais)}.`
      : `1ª parcela: ${formatarMoeda(primeira)}. As outras: ${formatarMoeda(demais)}.`;
  const cria = `O app vai criar ${quantasParcelas(faltam)}, ${ondeCaem(primeiraFatura, faltam)}.`;
  return `${valores} ${cria}${faltam > 1 ? ` Total: ${formatarMoeda(total)}.` : ''}`;
}

const quantasParcelas = (quantas: number) => (quantas === 1 ? '1 parcela' : `${quantas} parcelas`);

export function avisoDaCompraEmAndamento({
  parcelas,
  parcelasAnteriores,
  primeiraFatura,
}: CompraEmAndamento): string {
  const numero = numeroDaParcela({ parcela: 1, parcelas, parcelasAnteriores });
  return `Compra salva. A parcela ${numero} está na fatura de ${formatarMes(primeiraFatura)}.`;
}

/** A parcelada cai em várias faturas: diz só onde está a primeira parcela. */
export function avisoDaCompraNova(
  { tipo, parcelas }: Pick<DadosNovaCompra, 'tipo' | 'parcelas'>,
  primeiraFatura: Mes,
): string {
  const mes = formatarMes(primeiraFatura);
  if (tipo === 'ESTORNO') return `Estorno salvo na fatura de ${mes}.`;
  if (parcelas === 1) return `Compra salva na fatura de ${mes}.`;
  return `Compra salva. A primeira parcela está na fatura de ${mes}.`;
}
