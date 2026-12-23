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
 *
 * @param creditoAnterior o que sobrou a favor da pessoa na fatura anterior e abate esta; zero se não sobrou nada
 * @param total os itens mais o crédito da anterior
 * @param quitadaNa a fatura paga que levou junto esta, que fechou sem cobrança; nula nas outras. Ver
 *     {@link FaturasDoCartao#quitadas}
 */
public record Fatura(
        YearMonth mesReferencia,
        DatasDaFatura datas,
        List<ItemDaFatura> itens,
        BigDecimal creditoAnterior,
        BigDecimal total,
        SituacaoFatura situacao,
        YearMonth quitadaNa) {

    /**
     * @param compras as do cartão; as que não têm parcela neste mês são ignoradas
     * @param creditoAnterior vem de {@link FaturasDoCartao}, que conhece as outras faturas
     * @param paga se a fatura tem um lançamento de pagamento
     * @param hoje vem de quem chama, no fuso do usuário
     */
    public static Fatura calcular(
            CicloDoCartao ciclo,
            YearMonth mes,
            List<Compra> compras,
            BigDecimal creditoAnterior,
            boolean paga,
            YearMonth quitadaNa,
            LocalDate hoje) {
        List<ItemDaFatura> itens = compras.stream()
                .filter(compra -> compra.temParcelaEm(mes))
                .map(compra -> new ItemDaFatura(compra, compra.parcelaEm(mes)))
                .toList();
        BigDecimal total = creditoAnterior;
        for (ItemDaFatura item : itens) {
            total = total.add(item.valor());
        }
        DatasDaFatura datas = ciclo.datasDe(mes);
        SituacaoFatura situacao = situacao(ciclo, mes, datas, total, paga, hoje);
        return new Fatura(mes, datas, itens, creditoAnterior, total, situacao, quitadaNa);
    }

    /** O que um total deixa para a fatura seguinte: tudo que está a favor da pessoa. */
    public static BigDecimal creditoDe(BigDecimal total) {
        return total.signum() > 0 ? total : BigDecimal.ZERO.setScale(2);
    }

    /** A paga não deixa nada: foi paga pelo total. */
    public BigDecimal creditoParaAProxima() {
        return creditoDe(situacao == SituacaoFatura.PAGA ? BigDecimal.ZERO : total);
    }

    /** As compras e os estornos do mês, sem o crédito que veio da anterior. */
    public BigDecimal totalDosItens() {
        return total.subtract(creditoAnterior);
    }

    public boolean isAPagar() {
        return situacao == SituacaoFatura.FECHADA || situacao == SituacaoFatura.ATRASADA;
    }

    /** Se a pessoa ainda deve o total: na aberta, nas futuras e nas que esperam pagamento. */
    public boolean isDevida() {
        return situacao != SituacaoFatura.PAGA && total.signum() < 0;
    }

    /**
     * Se as parcelas dela ainda faltam pagar. A que fechou sem cobrança também não falta: um estorno ou o crédito da
     * anterior cobriu tudo, e não dá para pagá-la.
     */
    public boolean faltaPagar() {
        return situacao != SituacaoFatura.PAGA && situacao != SituacaoFatura.SEM_COBRANCA && quitadaNa == null;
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
