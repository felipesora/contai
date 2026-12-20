package br.com.contai.domain.recorrencia.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class OcorrenciaTest {

    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private final Clock clock = Clock.fixed(Instant.parse("2027-01-10T15:00:00Z"), ZoneOffset.UTC);

    private Ocorrencia nova() {
        return Ocorrencia.nova(UUID.randomUUID(), UUID.randomUUID(), JANEIRO, clock);
    }

    private Ocorrencia confirmada() {
        return Ocorrencia.reconstituir(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                JANEIRO,
                UUID.randomUUID(),
                null,
                false,
                null,
                Instant.now(clock));
    }

    @Test
    void novaNasceSemLancamentoSemPuloESemAjuste() {
        Ocorrencia o = nova();

        assertThat(o.getId()).isNotNull();
        assertThat(o.getMesReferencia()).isEqualTo(JANEIRO);
        assertThat(o.isConfirmada()).isFalse();
        assertThat(o.isPulada()).isFalse();
        assertThat(o.getDataAjustada()).isNull();
        assertThat(o.getCriadoEm()).isEqualTo(Instant.now(clock));
    }

    @Test
    void pularEDesfazer() {
        Ocorrencia o = nova();

        o.pular();
        assertThat(o.isPulada()).isTrue();
        o.pular();
        assertThat(o.isPulada()).isTrue();

        o.desfazerPulo();
        assertThat(o.isPulada()).isFalse();
        o.desfazerPulo();
        assertThat(o.isPulada()).isFalse();
    }

    @Test
    void pularMantemADataAjustada() {
        Ocorrencia o = nova();
        o.ajustarData(LocalDate.of(2027, 1, 11));

        o.pular();
        o.desfazerPulo();

        assertThat(o.getDataAjustada()).isEqualTo(LocalDate.of(2027, 1, 11));
    }

    @Test
    void naoPulaConfirmada() {
        Ocorrencia o = confirmada();

        assertThatThrownBy(o::pular)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Este mês já foi confirmado e não pode ser pulado.");
        assertThat(o.isPulada()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-12-01", "2027-01-11", "2027-02-28"})
    void ajustaDentroDeUmMesDoMesDeReferencia(String data) {
        Ocorrencia o = nova();

        o.ajustarData(LocalDate.parse(data));

        assertThat(o.getDataAjustada()).isEqualTo(LocalDate.parse(data));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-11-30", "2027-03-01"})
    void recusaAjusteAMaisDeUmMes(String data) {
        Ocorrencia o = nova();

        assertThatThrownBy(() -> o.ajustarData(LocalDate.parse(data)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A data ajustada deve ficar a no máximo um mês do mês de referência: de 01/12/2026 a"
                        + " 28/02/2027.");
        assertThat(o.getDataAjustada()).isNull();
    }

    @Test
    void dataNulaVoltaParaARegra() {
        Ocorrencia o = nova();
        o.ajustarData(LocalDate.of(2027, 1, 11));

        o.ajustarData(null);

        assertThat(o.getDataAjustada()).isNull();
    }

    @Test
    void naoAjustaConfirmada() {
        assertThatThrownBy(() -> confirmada().ajustarData(LocalDate.of(2027, 1, 11)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Este mês já foi confirmado: mude a data no lançamento.");
    }

    @Test
    void naoAjustaPuladaNemParaVoltarParaARegra() {
        Ocorrencia o = nova();
        o.pular();

        assertThatThrownBy(() -> o.ajustarData(LocalDate.of(2027, 1, 11)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Este mês foi pulado. Desfaça o pulo para ajustar a data.");
        assertThatThrownBy(() -> o.ajustarData(null)).isInstanceOf(RegraDeNegocioException.class);
    }

    // ---------- confirmar ----------

    @Test
    void confirmarLigaOLancamentoEMantemADataAjustada() {
        Ocorrencia o = nova();
        o.ajustarData(LocalDate.of(2027, 1, 11));
        UUID lancamento = UUID.randomUUID();

        o.confirmar(lancamento);

        assertThat(o.isConfirmada()).isTrue();
        assertThat(o.getLancamentoId()).isEqualTo(lancamento);
        assertThat(o.getDataAjustada()).isEqualTo(LocalDate.of(2027, 1, 11));
    }

    @Test
    void confirmarDeNovoERecusado() {
        Ocorrencia o = confirmada();
        UUID antes = o.getLancamentoId();

        assertThatThrownBy(() -> o.confirmar(UUID.randomUUID()))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Este mês já foi confirmado.");
        assertThat(o.getLancamentoId()).isEqualTo(antes);
    }

    @Test
    void confirmarPuladoERecusado() {
        Ocorrencia o = nova();
        o.pular();

        assertThatThrownBy(() -> o.confirmar(UUID.randomUUID()))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Este mês foi pulado. Desfaça o pulo para confirmar.");
        assertThat(o.isConfirmada()).isFalse();
    }
}
