import type { FaturaResumida } from '@/api/cartoes';
import type { DadosNovaCompra, Fatura, ItemDaFatura } from '@/features/cartao/api/faturas';
import { dividirEmParcelas, type ValorApi } from '@/lib/dinheiro';
import { formatarData, formatarMoeda } from '@/lib/formatadores';
import { formatarMes, somarMeses, type Mes } from '@/lib/mes';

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

/** Com uma parcela em fatura paga, a compra inteira não muda mais: o backend recusa. */
export function temParcelaPaga(
  item: Pick<ItemDaFatura, 'primeiraFatura' | 'parcelas'>,
  faturas: Pick<FaturaResumida, 'mesReferencia' | 'situacao'>[],
): boolean {
  const ultima = ultimaFatura(item);
  return faturas.some(
    (f) =>
      f.situacao === 'PAGA' && f.mesReferencia >= item.primeiraFatura && f.mesReferencia <= ultima,
  );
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
