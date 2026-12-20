package br.com.contai.domain.fatura.model;

import br.com.contai.domain.cartao.model.Compra;
import java.math.BigDecimal;

/** A parcela de uma compra que cai na fatura; a compra à vista e o estorno têm só a parcela 1. */
public record ItemDaFatura(Compra compra, int parcela) {

    public BigDecimal valor() {
        return compra.valorDaParcela(parcela);
    }
}
