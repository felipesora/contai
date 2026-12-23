package br.com.contai.domain.fatura.model;

import br.com.contai.domain.cartao.model.Compra;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * Uma compra parcelada que ainda não foi toda paga.
 *
 * @param restantes as parcelas que faltam pagar, da mais antiga para a mais nova; nunca vazia
 */
public record ParceladaEmAndamento(Compra compra, List<ItemDaFatura> restantes) {

    /** Soma as parcelas em vez de multiplicar: a primeira pode ter centavos a mais. */
    public BigDecimal valorRestante() {
        return restantes.stream().map(ItemDaFatura::valor).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public ItemDaFatura proxima() {
        return restantes.getFirst();
    }

    public YearMonth proximaFatura() {
        return compra.getPrimeiraFatura().plusMonths(proxima().parcela() - 1L);
    }
}
