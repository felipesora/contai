package br.com.contai.domain.cartao.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** As linhas da tabela da issue #276 ficam no CompraEmAndamentoUseCasesTest, que confere as duas entradas. */
class ParceladaInformadaTest {

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);

    @Test
    void sobraDosCentavosSoEntraComAPrimeiraParcela() {
        assertThat(falta("-100.00", 3, 0, false).valor()).isEqualByComparingTo("-100.00");
        assertThat(falta("-100.00", 3, 0, true).valor()).isEqualByComparingTo("-66.66");
        assertThat(falta("-100.00", 3, 1, false).valor()).isEqualByComparingTo("-66.66");
        assertThat(falta("-100.47", 48, 47, false).valor()).isEqualByComparingTo("-2.09");
    }

    @Test
    void viraOAno() {
        YearMonth dezembro = YearMonth.of(2026, 12);
        ParceladaInformada informada = new ParceladaInformada(new BigDecimal("-600.00"), 3, 0, true, dezembro);

        assertThat(informada.oQueFalta(dezembro).primeiraFatura()).isEqualTo(JANEIRO);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 1, 49})
    void recusaParcelasForaDosLimites(int parcelas) {
        recusa("Uma compra parcelada tem de 2 a 48 parcelas.", "-600.00", parcelas, 0, false);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 3, 4})
    void recusaPagasForaDosLimites(int pagas) {
        recusa("As parcelas já pagas devem ser de 0 a 2.", "-600.00", 3, pagas, false);
    }

    @Test
    void recusaValorInvalido() {
        recusa("Cada parcela deve ter pelo menos R$ 0,01.", "-0.02", 3, 0, false);
        String sinal = "Valor inválido: compra é negativa, estorno é positivo e nenhum dos dois é zero.";
        recusa(sinal, "600.00", 3, 0, false);
        recusa(sinal, "0.00", 3, 0, false);
    }

    @Test
    void recusaQuandoAUltimaJaEstaNoApp() {
        String mensagem = "Não falta nenhuma parcela: a última já está na fatura de 01/2027.";
        recusa(mensagem, "-300.00", 3, 2, true);
    }

    @ParameterizedTest
    @CsvSource({"2026-12", "2027-02"})
    void recusaSeAFaturaAtualNaoEhMaisADaTela(YearMonth daTela) {
        ParceladaInformada informada = new ParceladaInformada(new BigDecimal("-600.00"), 3, 0, false, daTela);

        assertThatThrownBy(() -> informada.oQueFalta(JANEIRO))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A fatura atual agora é a de 01/2027. Confira de novo quantas parcelas você já pagou.");
    }

    private static CompraEmAndamento falta(String valor, int parcelas, int pagas, boolean incluida) {
        return new ParceladaInformada(new BigDecimal(valor), parcelas, pagas, incluida, JANEIRO).oQueFalta(JANEIRO);
    }

    private static void recusa(String mensagem, String valor, int parcelas, int pagas, boolean incluida) {
        assertThatThrownBy(() -> falta(valor, parcelas, pagas, incluida))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage(mensagem);
    }
}
