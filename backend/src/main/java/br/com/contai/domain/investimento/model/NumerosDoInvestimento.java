package br.com.contai.domain.investimento.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Objects;

/**
 * Os quatro números da ADR 0030, de um produto ou do total de vários.
 *
 * @param rendimento pode ser negativo; nulo quando ainda não se sabe, porque nenhum valor foi informado
 */
public record NumerosDoInvestimento(
        BigDecimal valorAtual, BigDecimal aplicado, BigDecimal resgatado, BigDecimal rendimento) {

    private static final BigDecimal CEM = new BigDecimal("100");

    /** Rendimento sobre o aplicado, com uma casa. Nulo sem rendimento ou sem nada aplicado. */
    public BigDecimal rendimentoPercentual() {
        if (rendimento == null || aplicado.signum() <= 0) {
            return null;
        }
        return rendimento.multiply(CEM).divide(aplicado, 1, RoundingMode.HALF_UP);
    }

    /** O rendimento soma só os conhecidos, e é nulo se nenhum for. */
    public static NumerosDoInvestimento somar(Collection<NumerosDoInvestimento> produtos) {
        BigDecimal valorAtual = BigDecimal.ZERO;
        BigDecimal aplicado = BigDecimal.ZERO;
        BigDecimal resgatado = BigDecimal.ZERO;
        for (NumerosDoInvestimento produto : produtos) {
            valorAtual = valorAtual.add(produto.valorAtual);
            aplicado = aplicado.add(produto.aplicado);
            resgatado = resgatado.add(produto.resgatado);
        }
        BigDecimal rendimento = produtos.stream()
                .map(NumerosDoInvestimento::rendimento)
                .filter(Objects::nonNull)
                .reduce(BigDecimal::add)
                .orElse(null);
        return new NumerosDoInvestimento(valorAtual, aplicado, resgatado, rendimento);
    }
}
