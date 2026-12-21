package br.com.contai.application.conta.dto;

import java.math.BigDecimal;

/** Os lançamentos de hoje que a correção do saldo vai tratar como já incluídos: quantos e a soma, com sinal. */
public record LancamentosDeHojeDto(int quantidade, BigDecimal total) {}
