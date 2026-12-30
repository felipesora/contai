package br.com.contai.domain.painel.model;

import br.com.contai.domain.painel.model.FormaNoCartao.Parcela;
import br.com.contai.domain.painel.model.Movimento.Tipo;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedSet;

/**
 * De onde sai o quanto sobra numa forma de pagar, como num extrato que começa hoje e para em algumas datas. Tudo em
 * centavos, para fechar.
 *
 * @param etapas em ordem de data; nunca vazia
 * @param vencimentoDaPrimeiraParcela nulo à vista
 * @param parcelasAPagar as que vencem depois da última etapa; zero à vista
 * @param faltaPagar o valor delas
 */
public record ContaDaCompra(
        List<Etapa> etapas, LocalDate vencimentoDaPrimeiraParcela, int parcelasAPagar, BigDecimal faltaPagar) {

    /**
     * O que acontece depois da etapa anterior, ou desde hoje na primeira, até {@code ate}. Fecha com a anterior: sobra
     * dela, ou o saldo atual, + receitas − despesas − faturas − compra − gasto do dia a dia = sobra.
     *
     * @param vesperaDeReceber há receita prevista para o dia seguinte
     * @param faturas sem esta compra
     * @param compra o que ela tira do saldo. Pode ser menos que as parcelas, se um crédito de estorno as abate
     * @param parcelasPagas quantas vencem de hoje até a data, contando as das etapas anteriores; nulo à vista
     * @param gastoDoDiaADia nulo se ainda não se conhece
     * @param sobra a única que pode ser negativa
     */
    public record Etapa(
            LocalDate ate,
            boolean vesperaDeReceber,
            BigDecimal receitas,
            BigDecimal despesas,
            BigDecimal faturas,
            BigDecimal compra,
            Integer parcelasPagas,
            BigDecimal gastoDoDiaADia,
            BigDecimal sobra) {}

    public ContaDaCompra {
        etapas = List.copyOf(etapas);
    }

    /**
     * @param forma nula à vista
     * @param datas onde a conta para
     * @param gastoPorDia nulo se ainda não se conhece
     */
    static ContaDaCompra calcular(
            PedidoDeCompra pedido, FormaNoCartao forma, SortedSet<LocalDate> datas, BigDecimal gastoPorDia) {
        List<Etapa> etapas = new ArrayList<>();
        Etapa anterior = null;
        for (LocalDate ate : datas) {
            Etapa desdeHoje = desdeHoje(pedido, forma, ate, gastoPorDia);
            etapas.add(anterior == null ? desdeHoje : depoisDe(anterior, desdeHoje));
            anterior = desdeHoje;
        }
        List<Parcela> depois = forma == null
                ? List.of()
                : forma.parcelas().stream()
                        .filter(p -> p.vencimento().isAfter(datas.last()))
                        .toList();
        return new ContaDaCompra(
                etapas,
                forma == null ? null : forma.parcelas().getFirst().vencimento(),
                depois.size(),
                depois.stream().map(Parcela::valor).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add));
    }

    private static Etapa desdeHoje(
            PedidoDeCompra pedido, FormaNoCartao forma, LocalDate ate, BigDecimal gastoPorDia) {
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
        BigDecimal sobra = gastoPorDia == null
                ? semOGasto
                : semOGasto
                        .subtract(gastoPorDia.multiply(BigDecimal.valueOf(ChronoUnit.DAYS.between(pedido.hoje(), ate))))
                        .setScale(2, RoundingMode.HALF_UP);
        return new Etapa(
                ate,
                recebeEm(pedido.movimentos(), ate.plusDays(1)),
                receitas,
                despesas,
                faturas,
                compra,
                forma == null ? null : parcelasAte(forma, ate),
                // Pela diferença: a média por dia não é exata, e arredondada por fora a conta não fecharia
                gastoPorDia == null ? null : semOGasto.subtract(sobra),
                sobra);
    }

    /** As duas contam desde hoje. */
    private static Etapa depoisDe(Etapa anterior, Etapa etapa) {
        return new Etapa(
                etapa.ate(),
                etapa.vesperaDeReceber(),
                etapa.receitas().subtract(anterior.receitas()),
                etapa.despesas().subtract(anterior.despesas()),
                etapa.faturas().subtract(anterior.faturas()),
                etapa.compra().subtract(anterior.compra()),
                etapa.parcelasPagas(),
                etapa.gastoDoDiaADia() == null
                        ? null
                        : etapa.gastoDoDiaADia().subtract(anterior.gastoDoDiaADia()),
                etapa.sobra());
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
