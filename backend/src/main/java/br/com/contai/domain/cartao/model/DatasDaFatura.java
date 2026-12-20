package br.com.contai.domain.cartao.model;

import java.time.LocalDate;

public record DatasDaFatura(LocalDate fechamento, LocalDate vencimento) {}
