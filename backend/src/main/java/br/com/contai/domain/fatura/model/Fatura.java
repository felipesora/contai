package br.com.contai.domain.fatura.model;

import br.com.contai.domain.cartao.model.CicloDoCartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.DatasDaFatura;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Fatura montada na hora, sem gravar nada (ADR 0027). O total tem o sinal das compras: negativo é o que a pessoa deve.
 */
public record Fatura(
        YearMonth mesReferencia,
        DatasDaFatura datas,
        List<ItemDaFatura> itens,
        BigDecimal total,
        SituacaoFatura situacao) {

    /**
     * @param compras as do cartão; as que não têm parcela neste mês são ignoradas
     * @param paga se a fatura tem um lançamento de pagamento
     * @param hoje vem de quem chama, no fuso do usuário
     */
    public static Fatura calcular(
            CicloDoCartao ciclo, YearMonth mes, List<Compra> compras, boolean paga, LocalDate hoje) {
        List<ItemDaFatura> itens = compras.stream()
                .filter(compra -> compra.temParcelaEm(mes))
                .map(compra -> new ItemDaFatura(compra, compra.parcelaEm(mes)))
                .toList();
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (ItemDaFatura item : itens) {
            total = total.add(item.valor());
        }
        DatasDaFatura datas = ciclo.datasDe(mes);
        return new Fatura(mes, datas, itens, total, situacao(ciclo, mes, datas, total, paga, hoje));
    }

    public boolean isAPagar() {
        return situacao == SituacaoFatura.FECHADA || situacao == SituacaoFatura.ATRASADA;
    }

    /** Se o total ainda ocupa o limite do cartão: a aberta, as futuras e as que esperam pagamento. */
    public boolean isPendente() {
        return situacao != SituacaoFatura.PAGA && situacao != SituacaoFatura.SEM_COBRANCA;
    }

    private static SituacaoFatura situacao(
            CicloDoCartao ciclo, YearMonth mes, DatasDaFatura datas, BigDecimal total, boolean paga, LocalDate hoje) {
        if (paga) {
            return SituacaoFatura.PAGA;
        }
        YearMonth aberta = ciclo.faturaDe(hoje);
        if (mes.isAfter(aberta)) {
            return SituacaoFatura.FUTURA;
        }
        if (mes.equals(aberta)) {
            return SituacaoFatura.ABERTA;
        }
        if (total.signum() >= 0) {
            return SituacaoFatura.SEM_COBRANCA;
        }
        return hoje.isAfter(datas.vencimento()) ? SituacaoFatura.ATRASADA : SituacaoFatura.FECHADA;
    }
}
