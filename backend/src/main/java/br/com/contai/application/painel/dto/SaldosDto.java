package br.com.contai.application.painel.dto;

import br.com.contai.domain.painel.model.SaldoPrevisto;
import java.math.BigDecimal;
import java.time.YearMonth;

/** Os três cards do topo do painel. {@code previsto} é nulo em mês passado. */
public record SaldosDto(YearMonth mes, BigDecimal saldoAtual, BigDecimal totalInvestido, SaldoPrevisto previsto) {}
