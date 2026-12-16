package br.com.contai.domain.lancamento.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class LancamentoTest {

    private static final LocalDate DIA_14 = LocalDate.of(2026, 12, 14);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), ZoneOffset.UTC);
    private final UUID userId = UUID.randomUUID();
    private final UUID contaId = UUID.randomUUID();

    private Lancamento criar(TipoLancamento tipo, String valor) {
        return Lancamento.criar(userId, contaId, tipo, new BigDecimal(valor), DIA_14, "Mercado", false, clock);
    }

    private Lancamento saldoInicial(String valor) {
        return Lancamento.criarSaldoInicial(userId, contaId, new BigDecimal(valor), DIA_14, clock);
    }

    @Nested
    class Criar {

        @ParameterizedTest
        @CsvSource({"RECEITA, 4000.00", "DESPESA, -120.35"})
        void aceitaValorComOSinalDoTipo(TipoLancamento tipo, String valor) {
            Lancamento l = criar(tipo, valor);

            assertThat(l.getTipo()).isEqualTo(tipo);
            assertThat(l.getValor()).isEqualByComparingTo(valor);
            assertThat(l.getTransferenciaId()).isNull();
        }

        @ParameterizedTest
        @CsvSource({"RECEITA, -10.00", "RECEITA, 0.00", "DESPESA, 10.00", "DESPESA, 0.00"})
        void recusaValorComSinalErradoOuZero(TipoLancamento tipo, String valor) {
            assertThatThrownBy(() -> criar(tipo, valor)).isInstanceOf(RegraDeNegocioException.class);
        }

        @ParameterizedTest
        @EnumSource(
                value = TipoLancamento.class,
                names = {"TRANSFERENCIA", "SALDO_INICIAL"})
        void naoCriaTransferenciaNemSaldoInicialDireto(TipoLancamento tipo) {
            assertThatThrownBy(() -> criar(tipo, "10.00")).isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void recusaValorComMaisDeDuasCasas() {
            assertThatThrownBy(() -> criar(TipoLancamento.RECEITA, "10.005"))
                    .isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void recusaLancamentoSemData() {
            assertThatThrownBy(() -> Lancamento.criar(
                            userId, contaId, TipoLancamento.RECEITA, BigDecimal.TEN, null, null, false, clock))
                    .isInstanceOf(RegraDeNegocioException.class);
        }
    }

    @Nested
    class Editar {

        @Test
        void atualizaValorDataDescricaoEResposta() {
            Lancamento l = criar(TipoLancamento.DESPESA, "-10.00");

            l.editar(new BigDecimal("-25.50"), DIA_14.plusDays(1), "Feira", true);

            assertThat(l.getValor()).isEqualByComparingTo("-25.50");
            assertThat(l.getData()).isEqualTo(DIA_14.plusDays(1));
            assertThat(l.getDescricao()).isEqualTo("Feira");
            assertThat(l.isIncluidoNoSaldoInicial()).isTrue();
        }

        @Test
        void recusaSinalErrado() {
            Lancamento l = criar(TipoLancamento.DESPESA, "-10.00");

            assertThatThrownBy(() -> l.editar(new BigDecimal("10.00"), DIA_14, null, false))
                    .isInstanceOf(RegraDeNegocioException.class);
        }
    }

    @Nested
    class SaldoInicial {

        @ParameterizedTest
        @ValueSource(strings = {"100.00", "0.00", "-350.00"})
        void aceitaQualquerSinal(String valor) {
            Lancamento l = saldoInicial(valor);

            assertThat(l.getTipo()).isEqualTo(TipoLancamento.SALDO_INICIAL);
            assertThat(l.getValor()).isEqualByComparingTo(valor);
        }

        @Test
        void naoEEditadoPeloUsuario() {
            Lancamento l = saldoInicial("100.00");

            assertThatThrownBy(() -> l.editar(BigDecimal.ONE, DIA_14, null, false))
                    .isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void recalcularTrocaOValorEAData() {
            Lancamento l = saldoInicial("4100.00");

            l.recalcularSaldoInicial(new BigDecimal("100.00"), LocalDate.of(2026, 12, 5));

            assertThat(l.getValor()).isEqualByComparingTo("100.00");
            assertThat(l.getData()).isEqualTo(LocalDate.of(2026, 12, 5));
        }

        @Test
        void soOSaldoInicialERecalculado() {
            Lancamento l = criar(TipoLancamento.RECEITA, "10.00");

            assertThatThrownBy(() -> l.recalcularSaldoInicial(BigDecimal.ONE, DIA_14))
                    .isInstanceOf(IllegalStateException.class);
        }
    }
}
