import { z } from 'zod';
import type { FaturaDaCompra } from '@/api/cartoes';
import type { DadosNovaCompra } from '@/features/cartao/api/faturas';
import { MAIOR_FALTAM, parcela } from '@/features/cartao/lib/esquemasCartao';
import { deCentavos, lerValorDigitado, negar, paraCentavos } from '@/lib/dinheiro';
import { somarMeses, type Mes } from '@/lib/mes';
import { numeroEntre } from '@/lib/regraDeData';

export const esquemaParcelada = parcela.extend({
  /** Se a parcela da fatura atual já foi contada no app. */
  jaEstaNaAtual: z.enum(['SIM', 'NAO']),
  // "" é a opção "Sem categoria" do select; vira null antes de enviar
  categoriaId: z.string(),
});

export type FormParcelada = z.infer<typeof esquemaParcelada>;

export const PARCELADA_VAZIA: FormParcelada = {
  descricao: '',
  valor: '',
  jaEstaNaAtual: 'SIM',
  faltam: '',
  categoriaId: '',
};

/**
 * Em que fatura as parcelas começam. A atual vem da API, e não das datas no navegador, porque o fechamento pode ter
 * sido ajustado. Se ela não recebe mais compras, só a próxima serve, e não há o que perguntar.
 */
export function inicioDasParcelas(
  { sugerida, opcoes }: FaturaDaCompra,
  jaEstaNaAtual: FormParcelada['jaEstaNaAtual'],
) {
  const recebe = (mes: Mes) => opcoes.some((o) => o.mesReferencia === mes);
  const atual = sugerida.mesReferencia;
  const pergunta = recebe(atual);
  const primeira = pergunta && jaEstaNaAtual === 'NAO' ? atual : somarMeses(atual, 1);
  return { atual, pergunta, primeira, recebe: recebe(primeira) };
}

/** A conta que a pessoa faria, em centavos. Null enquanto falta algum dos dois campos. Os valores são positivos. */
export function parceladaDigitada(form: Pick<FormParcelada, 'valor' | 'faltam'>) {
  const valorDaParcela = lerValorDigitado(form.valor);
  const quantas = form.faltam.trim();
  if (!valorDaParcela || valorDaParcela === '0.00' || !numeroEntre(quantas, MAIOR_FALTAM)) {
    return null;
  }
  return {
    valorDaParcela,
    faltam: Number(quantas),
    total: deCentavos(paraCentavos(valorDaParcela) * BigInt(quantas)),
  };
}

/** O formulário já validado, como a API recebe: a mesma compra que o cadastro do cartão cria. */
export function paraCompra(form: FormParcelada, primeira: Mes, hoje: string): DadosNovaCompra {
  const { total, faltam } = parceladaDigitada(form)!;
  return {
    tipo: 'COMPRA',
    valor: negar(total),
    parcelas: faltam,
    data: hoje,
    descricao: form.descricao || null,
    categoriaId: form.categoriaId || null,
    // Sempre enviada: sem ela, o app escolheria pela data, e mudaria a compra de fatura com as datas do cartão
    mesFatura: primeira,
  };
}
