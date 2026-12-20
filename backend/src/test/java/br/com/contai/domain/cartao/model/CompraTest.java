package br.com.contai.domain.cartao.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CompraTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 14);
    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final YearMonth FEVEREIRO = YearMonth.of(2027, 2);

    private final RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(5), RegraDeData.diaFixo(10));
    private final Cartao cartao = Cartao.criar(UUID.randomUUID(), regras);

    @Test
    void compraEDoMesmoUsuarioDoCartao() {
        Compra compra = compra("-300.00", 3);

        assertThat(compra.getId()).isNotNull();
        assertThat(compra.getCartaoId()).isEqualTo(cartao.getId());
        assertThat(compra.getUserId()).isEqualTo(cartao.getUserId());
        assertThat(compra.getData()).isEqualTo(HOJE);
    }

    @ParameterizedTest(name = "{0} em {1}x: primeira {2}, outras {3}")
    @CsvSource({
        "-300.00,  3, -100.00, -100.00",
        "-100.00,  3,  -33.34,  -33.33",
        "-100.47, 48,   -2.24,   -2.09",
        "  -0.48, 48,   -0.01,   -0.01",
        "  -0.05,  3,   -0.03,   -0.01"
    })
    void sobraDeCentavosFicaNaPrimeiraParcela(String total, int parcelas, String primeira, String outras) {
        Compra compra = compra(total, parcelas);

        assertThat(compra.valorDaParcela(1)).isEqualByComparingTo(primeira);
        for (int numero = 2; numero <= parcelas; numero++) {
            assertThat(compra.valorDaParcela(numero)).isEqualByComparingTo(outras);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.48", "-1.00", "-99.99", "-1234.56", "-9999999999.99"})
    void parcelasSomamExatamenteOTotal(String total) {
        for (int parcelas = 1; parcelas <= 48; parcelas++) {
            Compra compra = compra(total, parcelas);
            BigDecimal soma = BigDecimal.ZERO;
            for (int numero = 1; numero <= parcelas; numero++) {
                soma = soma.add(compra.valorDaParcela(numero));
            }

            assertThat(soma).isEqualByComparingTo(total);
        }
    }

    @Test
    void estornoTemUmaParcelaPositiva() {
        Compra estorno = Compra.criar(cartao, TipoCompra.ESTORNO, new BigDecimal("50.00"), 1, HOJE, JANEIRO);

        assertThat(estorno.valorDaParcela(1)).isEqualByComparingTo("50.00");
        assertThat(estorno.getUltimaFatura()).isEqualTo(JANEIRO);
    }

    @Test
    void parcelasAtravessamOAno() {
        Compra compra = Compra.criar(cartao, TipoCompra.COMPRA, new BigDecimal("-300.00"), 3, HOJE, DEZEMBRO);

        assertThat(compra.getUltimaFatura()).isEqualTo(FEVEREIRO);
        assertThat(compra.temParcelaEm(NOVEMBRO)).isFalse();
        assertThat(compra.parcelaEm(DEZEMBRO)).isEqualTo(1);
        assertThat(compra.parcelaEm(JANEIRO)).isEqualTo(2);
        assertThat(compra.parcelaEm(FEVEREIRO)).isEqualTo(3);
        assertThat(compra.temParcelaEm(YearMonth.of(2027, 3))).isFalse();
    }

    @Test
    void pedirUmaParcelaQueNaoExisteEErroDeProgramacao() {
        Compra compra = compra("-300.00", 3);

        assertThatThrownBy(() -> compra.parcelaEm(DEZEMBRO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> compra.valorDaParcela(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> compra.valorDaParcela(4)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource({"COMPRA, 300.00", "COMPRA, 0.00", "ESTORNO, -50.00", "ESTORNO, 0.00"})
    void recusaSinalErradoOuZero(TipoCompra tipo, BigDecimal valor) {
        assertThatThrownBy(() -> Compra.criar(cartao, tipo, valor, 1, HOJE, JANEIRO))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("Valor inválido");
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 49})
    void recusaParcelasForaDosLimites(int parcelas) {
        assertThatThrownBy(() -> compra("-300.00", parcelas))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("de 1 a 48");
    }

    @Test
    void recusaParcelaMenorQueUmCentavo() {
        assertThatThrownBy(() -> compra("-0.02", 3))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("R$ 0,01");
    }

    @Test
    void recusaEstornoParcelado() {
        BigDecimal valor = new BigDecimal("50.00");

        assertThatThrownBy(() -> Compra.criar(cartao, TipoCompra.ESTORNO, valor, 2, HOJE, JANEIRO))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("estorno não pode ser parcelado");
    }

    private Compra compra(String valor, int parcelas) {
        return Compra.criar(cartao, TipoCompra.COMPRA, new BigDecimal(valor), parcelas, HOJE, JANEIRO);
    }
}
