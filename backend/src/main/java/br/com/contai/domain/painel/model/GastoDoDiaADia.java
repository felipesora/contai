package br.com.contai.domain.painel.model;

import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.recorrencia.model.Ocorrencia;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Quanto a pessoa gasta com o que não está cadastrado como compromisso: mercado, transporte, lazer (ADR 0031). Sem
 * descontar isso, o que o app não conhece pareceria dinheiro sobrando.
 *
 * @param total positivo ou zero
 * @param dias os dias do período, de 1 em diante
 */
public record GastoDoDiaADia(BigDecimal total, int dias) {

    private static final int CASAS_DA_MEDIA = 20;
    private static final BigDecimal DIAS_DO_ANO = BigDecimal.valueOf(365);
    private static final BigDecimal MESES_DO_ANO = BigDecimal.valueOf(12);

    /** O primeiro dia do período, que vai até ontem. */
    public static LocalDate inicioDoPeriodo(LocalDate primeiraConta, LocalDate hoje) {
        LocalDate maisAntigo = hoje.minusDays(LimitesDaCompra.DIAS_DE_HISTORICO);
        return primeiraConta.isAfter(maisAntigo) ? primeiraConta : maisAntigo;
    }

    /**
     * O que já está na projeção fica de fora, para não contar duas vezes: recorrências confirmadas, porque a próxima já
     * é um compromisso, e compras parceladas, porque as parcelas também são. O valor inicial do cartão são semanas de
     * gasto num dia só.
     *
     * @param lancamentos de qualquer tipo e data; só entram as despesas do período
     * @param compras de todos os cartões e de qualquer data; vale a data da compra
     * @param ocorrencias todas as do usuário
     * @param primeiraConta o dia em que a conta mais antiga foi criada, antes de hoje
     */
    public static GastoDoDiaADia calcular(
            List<Lancamento> lancamentos,
            List<Compra> compras,
            List<Ocorrencia> ocorrencias,
            LocalDate primeiraConta,
            LocalDate hoje) {
        LocalDate inicio = inicioDoPeriodo(primeiraConta, hoje);
        Set<UUID> daRecorrencia = new HashSet<>();
        for (Ocorrencia ocorrencia : ocorrencias) {
            daRecorrencia.add(ocorrencia.getLancamentoId());
            daRecorrencia.add(ocorrencia.getCompraId());
        }
        // Com o sinal dos lançamentos: despesa e compra negativas, estorno positivo
        BigDecimal soma = BigDecimal.ZERO.setScale(2);
        for (Lancamento lancamento : lancamentos) {
            if (lancamento.getTipo() == TipoLancamento.DESPESA
                    && noPeriodo(lancamento.getData(), inicio, hoje)
                    && !daRecorrencia.contains(lancamento.getId())) {
                soma = soma.add(lancamento.getValor());
            }
        }
        for (Compra compra : compras) {
            if (noPeriodo(compra.getData(), inicio, hoje)
                    && !compra.isParcelada()
                    && !compra.isValorInicialDaFatura()
                    && !daRecorrencia.contains(compra.getId())) {
                soma = soma.add(compra.getValor());
            }
        }
        return new GastoDoDiaADia(
                soma.negate().max(BigDecimal.ZERO.setScale(2)), (int) ChronoUnit.DAYS.between(inicio, hoje));
    }

    /**
     * A média, com casas de sobra: arredondar em centavos daria diferença de reais em 12 meses. Para baixo, para a dízima
     * nunca deixar negativo um saldo que dá exatamente zero.
     */
    public BigDecimal porDia() {
        return total.divide(BigDecimal.valueOf(dias), CASAS_DA_MEDIA, RoundingMode.DOWN);
    }

    /** Em centavos, para mostrar. */
    public BigDecimal porMes() {
        return total.multiply(DIAS_DO_ANO)
                .divide(MESES_DO_ANO.multiply(BigDecimal.valueOf(dias)), 2, RoundingMode.HALF_UP);
    }

    private static boolean noPeriodo(LocalDate data, LocalDate inicio, LocalDate hoje) {
        return !data.isBefore(inicio) && data.isBefore(hoje);
    }
}
