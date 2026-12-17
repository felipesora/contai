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
        return Lancamento.criar(userId, contaId, tipo, new BigDecimal(valor), DIA_14, "Mercado", false, DIA_14, clock);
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
                            userId, contaId, TipoLancamento.RECEITA, BigDecimal.TEN, null, null, false, DIA_14, clock))
                    .isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void recusaDataDepoisDeHoje() {
            assertThatThrownBy(() -> Lancamento.criar(
                            userId,
                            contaId,
                            TipoLancamento.DESPESA,
                            new BigDecimal("-300.00"),
                            DIA_14.plusDays(1),
                            "Aluguel",
                            false,
                            DIA_14,
                            clock))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A data não pode ser depois de hoje.");
        }

        @Test
        void aceitaDataDeHojeEDoPassado() {
            assertThat(criar(TipoLancamento.RECEITA, "10.00").getData()).isEqualTo(DIA_14);
            assertThat(Lancamento.criar(
                                    userId,
                                    contaId,
                                    TipoLancamento.RECEITA,
                                    BigDecimal.TEN,
                                    DIA_14.minusYears(1),
                                    null,
                                    false,
                                    DIA_14,
                                    clock)
                            .getData())
                    .isEqualTo(DIA_14.minusYears(1));
        }
    }

    @Nested
    class Editar {

        @Test
        void atualizaValorDataDescricaoEResposta() {
            Lancamento l = criar(TipoLancamento.DESPESA, "-10.00");

            l.editar(new BigDecimal("-25.50"), DIA_14.minusDays(1), "Feira", true, DIA_14);

            assertThat(l.getValor()).isEqualByComparingTo("-25.50");
            assertThat(l.getData()).isEqualTo(DIA_14.minusDays(1));
            assertThat(l.getDescricao()).isEqualTo("Feira");
            assertThat(l.isIncluidoNoSaldoInicial()).isTrue();
        }

        @Test
        void recusaSinalErrado() {
            Lancamento l = criar(TipoLancamento.DESPESA, "-10.00");

            assertThatThrownBy(() -> l.editar(new BigDecimal("10.00"), DIA_14, null, false, DIA_14))
                    .isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void recusaDataDepoisDeHojeENaoMudaNada() {
            Lancamento l = criar(TipoLancamento.DESPESA, "-10.00");

            assertThatThrownBy(() -> l.editar(new BigDecimal("-20.00"), DIA_14.plusDays(1), null, false, DIA_14))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessage("A data não pode ser depois de hoje.");
            assertThat(l.getData()).isEqualTo(DIA_14);
            assertThat(l.getValor()).isEqualByComparingTo("-10.00");
        }
    }

    @Nested
    class MarcarComoIncluidoNoSaldoInicial {

        @Test
        void marcaReceitaOuDespesa() {
            Lancamento l = criar(TipoLancamento.DESPESA, "-10.00");

            l.marcarComoIncluidoNoSaldoInicial();

            assertThat(l.isIncluidoNoSaldoInicial()).isTrue();
        }

        @Test
        void marcaSoALinhaDeTransferenciaDaConta() {
            Transferencia t = Transferencia.criar(
                    userId, contaId, UUID.randomUUID(), BigDecimal.TEN, DIA_14, null, DIA_14, clock);

            t.saida().marcarComoIncluidoNoSaldoInicial();

            assertThat(t.saida().isIncluidoNoSaldoInicial()).isTrue();
            assertThat(t.entrada().isIncluidoNoSaldoInicial()).isFalse();
        }

        @Test
        void naoMarcaOSaldoInicial() {
            Lancamento l = saldoInicial("100.00");

            assertThatThrownBy(l::marcarComoIncluidoNoSaldoInicial).isInstanceOf(IllegalStateException.class);
            assertThat(l.isIncluidoNoSaldoInicial()).isFalse();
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

            assertThatThrownBy(() -> l.editar(BigDecimal.ONE, DIA_14, null, false, DIA_14))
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
