package br.com.contai.application.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class CalendarioTest {

    @Test
    void usaODiaDeSaoPauloENaoODeUtc() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T01:00:00Z"), ZoneOffset.UTC);

        assertThat(new Calendario(clock).hoje()).isEqualTo(LocalDate.of(2026, 12, 14));
    }

    @Test
    void depoisDaMeiaNoiteDeSaoPauloJaEOutroDia() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T03:00:00Z"), ZoneOffset.UTC);

        assertThat(new Calendario(clock).hoje()).isEqualTo(LocalDate.of(2026, 12, 15));
    }
}
