package br.com.contai.api.fatura.dto;

import java.time.LocalDate;

/** Data ausente ou nula volta para a da regra do cartão. */
public record AjustarDatasDaFaturaRequest(LocalDate fechamento, LocalDate vencimento) {}
