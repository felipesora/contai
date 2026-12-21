package br.com.contai.domain.painel.model;

import br.com.contai.domain.recorrencia.model.Previsto;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

/**
 * Como o saldo deve estar num dia (ADR 0028): saldo atual + receitas − despesas − faturas a pagar. Despesas e faturas
 * vêm negativas, como no resto da API, e por isso a conta é uma soma.
 */
public record SaldoPrevisto(BigDecimal saldo, BigDecimal receitas, BigDecimal despesas, BigDecimal faturas) {

    /**
     * @param contasDoSaldo as contas que formam o saldo atual. Uma recorrência em outra conta, de investimento ou
     *     arquivada, fica de fora, porque o dinheiro dela também não está no saldo atual
     */
    public static SaldoPrevisto calcular(BigDecimal saldoAtual, Compromissos compromissos, Set<UUID> contasDoSaldo) {
        BigDecimal receitas = BigDecimal.ZERO.setScale(2);
        BigDecimal despesas = BigDecimal.ZERO.setScale(2);
        for (Previsto previsto : compromissos.recorrenciasNaConta()) {
            if (!contasDoSaldo.contains(previsto.contaId())) {
                continue;
            }
            if (previsto.tipo() == TipoMovimento.RECEITA) {
                receitas = receitas.add(previsto.valor());
            } else {
                despesas = despesas.add(previsto.valor());
            }
        }
        BigDecimal faturas = BigDecimal.ZERO.setScale(2);
        for (FaturaAPagar fatura : compromissos.faturas()) {
            faturas = faturas.add(fatura.aPagar());
        }
        BigDecimal saldo = saldoAtual.add(receitas).add(despesas).add(faturas);
        return new SaldoPrevisto(saldo, receitas, despesas, faturas);
    }
}
