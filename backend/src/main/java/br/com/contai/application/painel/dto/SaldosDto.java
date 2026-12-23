package br.com.contai.application.painel.dto;

import br.com.contai.domain.painel.model.SaldoPrevisto;
import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Os três cards do topo do painel.
 *
 * @param rendimentoInvestido nulo se nenhum produto ativo tem valor informado
 * @param temInvestimentos se há produto ativo: total zero e rendimento nulo também acontecem com um produto
 * @param previsto nulo em mês passado
 */
public record SaldosDto(
        YearMonth mes,
        BigDecimal saldoAtual,
        BigDecimal totalInvestido,
        BigDecimal rendimentoInvestido,
        boolean temInvestimentos,
        SaldoPrevisto previsto) {}
