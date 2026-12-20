package br.com.contai.application.cartao.dto;

import java.math.BigDecimal;

/**
 * Compra parcelada antes de o cartão ser cadastrado.
 *
 * @param faltam as parcelas depois da fatura aberta: a da aberta já está no valor inicial dela
 */
public record ParcelaEmAndamento(String descricao, BigDecimal valorDaParcela, int faltam) {}
