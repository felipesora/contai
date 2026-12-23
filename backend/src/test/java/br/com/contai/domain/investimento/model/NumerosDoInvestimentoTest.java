package br.com.contai.domain.investimento.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NumerosDoInvestimentoTest {

    private static NumerosDoInvestimento numeros(String valorAtual, String aplicado, String rendimento) {
        return new NumerosDoInvestimento(
                new BigDecimal(valorAtual),
                new BigDecimal(aplicado),
                BigDecimal.ZERO,
                rendimento == null ? null : new BigDecimal(rendimento));
    }

    @ParameterizedTest(name = "{1} sobre {0} = {2}")
    @CsvSource({"6000.00, 231.75, 3.9", "3.00, 1.00, 33.3", "1000.00, 0.00, 0.0", "0.00, 10.00,", "-5.00, 10.00,"})
    void percentualTemUmaCasaEENuloSemNadaAplicado(String aplicado, String rendimento, BigDecimal esperado) {
        assertThat(numeros("0.00", aplicado, rendimento).rendimentoPercentual()).isEqualTo(esperado);
    }

    @Test
    void semRendimentoNaoHaPercentual() {
        assertThat(numeros("100.00", "100.00", null).rendimentoPercentual()).isNull();
    }

    /** O aplicado do produto sem valor informado entra na divisão: é o que a tela mostra ao lado. */
    @Test
    void totalSomaSoOsRendimentosConhecidos() {
        NumerosDoInvestimento total = NumerosDoInvestimento.somar(
                List.of(numeros("1100.00", "1000.00", "100.00"), numeros("9000.00", "9000.00", null)));

        assertThat(total.valorAtual()).isEqualByComparingTo("10100.00");
        assertThat(total.aplicado()).isEqualByComparingTo("10000.00");
        assertThat(total.rendimento()).isEqualByComparingTo("100.00");
        assertThat(total.rendimentoPercentual()).isEqualTo("1.0");
    }

    @Test
    void totalSemNenhumRendimentoConhecidoENulo() {
        assertThat(NumerosDoInvestimento.somar(List.of(numeros("5.00", "5.00", null)))
                        .rendimento())
                .isNull();

        NumerosDoInvestimento vazio = NumerosDoInvestimento.somar(List.of());
        assertThat(vazio.valorAtual()).isZero();
        assertThat(vazio.rendimento()).isNull();
    }
}
