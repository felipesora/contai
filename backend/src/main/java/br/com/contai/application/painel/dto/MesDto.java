package br.com.contai.application.painel.dto;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Receitas, despesas e investimentos de um mês, só do que já aconteceu. Os três são positivos. Em mês futuro os três
 * são nulos ("ainda não aconteceu"); em mês passado ou atual sem nada, são zero.
 */
public record MesDto(YearMonth mes, BigDecimal receitas, BigDecimal despesas, BigDecimal investimentos) {}
