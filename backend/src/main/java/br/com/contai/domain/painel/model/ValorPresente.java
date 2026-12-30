package br.com.contai.domain.painel.model;

import br.com.contai.domain.painel.model.FormaNoCartao.Parcela;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Quanto é preciso ter hoje, aplicado a uma taxa e já com o imposto de renda, para pagar as parcelas no vencimento de
 * cada uma. Sem arredondar.
 */
final class ValorPresente {

    private static final int CASAS = 10;

    private ValorPresente() {}

    static BigDecimal de(List<Parcela> parcelas, BigDecimal taxaAnual, LocalDate hoje) {
        BigDecimal total = BigDecimal.ZERO;
        for (Parcela parcela : parcelas) {
            long dias = ChronoUnit.DAYS.between(hoje, parcela.vencimento());
            total = total.add(parcela.valor().divide(fator(taxaAnual, dias), CASAS, RoundingMode.HALF_UP));
        }
        return total;
    }

    /** O fator não é dinheiro: por isso pode sair de {@code Math.pow}, que aceita expoente quebrado. */
    private static BigDecimal fator(BigDecimal taxaAnual, long dias) {
        double rendimento = Math.pow(1 + taxaAnual.doubleValue(), dias / 365.0) - 1;
        return BigDecimal.valueOf(1 + rendimento * (1 - impostoDeRenda(dias)));
    }

    /** A tabela regressiva da renda fixa. Com até 12 parcelas, nenhuma passa de 720 dias, a faixa seguinte. */
    private static double impostoDeRenda(long dias) {
        if (dias <= 180) {
            return 0.225;
        }
        return dias <= 360 ? 0.20 : 0.175;
    }
}
