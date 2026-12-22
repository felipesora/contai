import { z } from 'zod';
import type { PrevistoAConfirmar } from '@/api/previstos';
import { dataAteHoje, valorPositivo } from '@/lib/esquemasDeCampo';

/** No cartão, só importa se ele existe: a pessoa confirma que a cobrança apareceu na fatura. */
export function textoConfirmar({
  tipo,
  cartao,
}: {
  tipo: PrevistoAConfirmar['tipo'];
  cartao: object | null;
}): string {
  if (cartao) return 'Confirmar na fatura';
  return tipo === 'RECEITA' ? 'Recebi' : 'Paguei';
}

/** O que aconteceu, para o aviso depois de confirmar: a mesma frase em Recorrências e no Painel. */
export function textoConfirmado({
  nome,
  tipo,
  cartao,
}: {
  nome: string;
  tipo: PrevistoAConfirmar['tipo'];
  cartao: object | null;
}): string {
  if (cartao) return `${nome}: compra confirmada na fatura.`;
  return `${nome}: ${tipo === 'RECEITA' ? 'recebimento' : 'pagamento'} confirmado.`;
}

/** O que acontece ao confirmar no cartão, para a pessoa saber antes de clicar. */
export const DICA_CONFIRMAR_NO_CARTAO =
  'Confirme quando essa cobrança aparecer na fatura do cartão. Ela entra na fatura como uma compra.';

/** O que o botão de confirmar faz, no `title` e no `aria-description`: a mesma frase em Recorrências e no Painel. */
export function dicaConfirmar({
  tipo,
  cartao,
}: {
  tipo: PrevistoAConfirmar['tipo'];
  cartao: object | null;
}): string {
  if (cartao) return DICA_CONFIRMAR_NO_CARTAO;
  return tipo === 'RECEITA'
    ? 'Confirma que o dinheiro entrou e cria o lançamento.'
    : 'Confirma que essa conta foi paga e cria o lançamento.';
}

/** Sem as perguntas do saldo: ele só muda quando a fatura é paga (ADR 0027). */
export const esquemaConfirmarNoCartao = z.object({
  valor: valorPositivo,
  data: dataAteHoje,
  cartaoId: z.string().min(1, { error: 'Escolha o cartão.' }),
});

export type FormConfirmarNoCartao = z.infer<typeof esquemaConfirmarNoCartao>;
