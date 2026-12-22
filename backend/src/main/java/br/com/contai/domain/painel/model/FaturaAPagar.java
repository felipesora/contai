package br.com.contai.domain.painel.model;

import br.com.contai.domain.fatura.model.Fatura;
import br.com.contai.domain.recorrencia.model.Previsto;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Uma fatura ainda não paga, com as recorrências de cartão não confirmadas que cairiam nela (ADR 0028). Os valores têm
 * o sinal das compras: negativo é o que a pessoa deve.
 *
 * @param fatura a fatura calculada, com as compras e o crédito que a anterior já tem
 * @param recorrencias as recorrências de cartão pendentes que entram nesta fatura
 * @param creditoPrevisto o crédito da anterior depois das recorrências que ainda vão entrar nela: nunca maior que o da
 *     fatura calculada
 */
public record FaturaAPagar(UUID cartaoId, Fatura fatura, List<Previsto> recorrencias, BigDecimal creditoPrevisto) {

    public FaturaAPagar {
        recorrencias = List.copyOf(recorrencias);
    }

    /** O vencimento, já com ajuste: é por ele que a fatura entra num período. */
    public LocalDate vencimento() {
        return fatura.datas().vencimento();
    }

    /** Sem as recorrências: o que a tela da fatura mostra e o que o pagamento precisa bater. */
    public BigDecimal totalDaFatura() {
        return fatura.total();
    }

    public BigDecimal totalDasRecorrencias() {
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (Previsto recorrencia : recorrencias) {
            total = total.add(recorrencia.valor());
        }
        return total;
    }

    /** Compras, recorrências que ainda vão entrar e o crédito que deve vir da anterior. */
    public BigDecimal totalPrevisto() {
        return fatura.totalDosItens().add(totalDasRecorrencias()).add(creditoPrevisto);
    }

    /** O que sai do saldo: zero quando o total é a favor da pessoa, porque o app não recebe dinheiro de fatura. */
    public BigDecimal aPagar() {
        BigDecimal total = totalPrevisto();
        return total.signum() < 0 ? total : BigDecimal.ZERO.setScale(2);
    }
}
