package br.com.contai.application.cartao.dto;

import java.math.BigDecimal;
import java.time.YearMonth;

/** Quanto a pessoa já tem numa fatura em aberto ao cadastrar o cartão; negativo, como uma compra. */
public record ValorInicial(YearMonth mesReferencia, BigDecimal valor) {}
