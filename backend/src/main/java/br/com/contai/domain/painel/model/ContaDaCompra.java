package br.com.contai.domain.painel.model;

import br.com.contai.domain.painel.model.Movimento.Tipo;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * De onde sai o quanto sobra numa forma de pagar, linha a linha, como num extrato de hoje até {@code ate}. Tudo em
 * centavos, para fechar: saldo atual + receitas − despesas − faturas − compra − gasto do dia a dia = sobra.
 *
 * @param dias de hoje até {@code ate}; zero se for hoje
 * @param vesperaDeReceber há receita prevista para o dia seguinte
 * @param faturas sem esta compra
 * @param compra o que ela tira do saldo até a data. Pode ser menos que as parcelas pagas, se um crédito de estorno as
 *     abate
 * @param parcelasPagas quantas vencem até a data; nulo à vista
 * @param vencimentoDaPrimeiraParcela nulo à vista
 * @param gastoDoDiaADia nulo se ainda não se conhece
 * @param sobra a única que pode ser negativa
 */
public record ContaDaCompra(
        LocalDate ate,
        int dias,
        boolean vesperaDeReceber,
        BigDecimal receitas,
        BigDecimal despesas,
        BigDecimal faturas,
        BigDecimal compra,
        Integer parcelasPagas,
        LocalDate vencimentoDaPrimeiraParcela,
        BigDecimal gastoDoDiaADia,
        BigDecimal sobra) {

    /**
     * @param forma nula à vista
     * @param saldoProjetado o de {@code ate}, já com o gasto do dia a dia e sem arredondar; nulo se não se conhece o
     *     gasto
     */
    static ContaDaCompra calcular(
            PedidoDeCompra pedido, FormaNoCartao forma, LocalDate ate, BigDecimal saldoProjetado) {
        BigDecimal receitas = somar(pedido.movimentos(), Tipo.RECEITA, ate);
        BigDecimal despesas = somar(pedido.movimentos(), Tipo.DESPESA, ate).negate();
        BigDecimal faturas = somar(pedido.movimentos(), Tipo.FATURA, ate).negate();
        BigDecimal compra = forma == null
                ? pedido.valorAVista()
                : somar(forma.movimentos(), Tipo.FATURA, ate).negate().subtract(faturas);
        BigDecimal semOGasto = pedido.saldoAtual()
                .add(receitas)
                .subtract(despesas)
                .subtract(faturas)
                .subtract(compra);
        BigDecimal sobra = saldoProjetado == null ? semOGasto : saldoProjetado.setScale(2, RoundingMode.HALF_UP);
        return new ContaDaCompra(
                ate,
                (int) ChronoUnit.DAYS.between(pedido.hoje(), ate),
                recebeEm(pedido.movimentos(), ate.plusDays(1)),
                receitas,
                despesas,
                faturas,
                compra,
                forma == null ? null : parcelasAte(forma, ate),
                forma == null ? null : forma.parcelas().getFirst().vencimento(),
                // Pela diferença: a média por dia não é exata, e arredondada por fora a conta não fecharia
                saldoProjetado == null ? null : semOGasto.subtract(sobra),
                sobra);
    }

    private static BigDecimal somar(List<Movimento> movimentos, Tipo tipo, LocalDate ate) {
        return movimentos.stream()
                .filter(m -> m.tipo() == tipo && !m.data().isAfter(ate))
                .map(Movimento::valor)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    private static boolean recebeEm(List<Movimento> movimentos, LocalDate dia) {
        return movimentos.stream()
                .anyMatch(m -> m.tipo() == Tipo.RECEITA && m.data().equals(dia));
    }

    private static int parcelasAte(FormaNoCartao forma, LocalDate ate) {
        return (int) forma.parcelas().stream()
                .filter(p -> !p.vencimento().isAfter(ate))
                .count();
    }
}
