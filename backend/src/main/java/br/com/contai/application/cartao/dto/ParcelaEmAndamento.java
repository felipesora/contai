package br.com.contai.application.cartao.dto;

import java.math.BigDecimal;

/**
 * Compra parcelada antes de o cartão ser cadastrado, no formato antigo da API. Sai quando nenhuma tela o enviar mais
 * (issue #276); o novo é o {@link ParceladaDoCadastro}.
 *
 * @param faltam as parcelas depois da fatura aberta: a da aberta já está no valor inicial dela
 */
public record ParcelaEmAndamento(String descricao, BigDecimal valorDaParcela, int faltam) {}
