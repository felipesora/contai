package br.com.contai.domain.cartao.model;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * O que falta de uma compra parcelada feita antes de entrar no app. Sai de {@link ParceladaInformada#oQueFalta}.
 *
 * @param valor a soma das parcelas que faltam, negativa
 * @param parcelas as que faltam
 * @param parcelasAnteriores as que vieram antes da primeira que falta
 */
public record CompraEmAndamento(BigDecimal valor, int parcelas, int parcelasAnteriores, YearMonth primeiraFatura) {}
