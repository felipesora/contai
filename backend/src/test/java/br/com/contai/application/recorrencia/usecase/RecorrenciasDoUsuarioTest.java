package br.com.contai.application.recorrencia.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.contai.application.shared.Calendario;
import br.com.contai.application.support.RecorrenciaRepositoryEmMemoria;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecorrenciasDoUsuarioTest {

    @Test
    void mesAtualEODeSaoPauloENaoODoRelogioUtc() {
        // Em UTC já é 01/01/2027, mas em São Paulo ainda são 22h de 31/12/2026
        Clock clock = Clock.fixed(Instant.parse("2027-01-01T01:00:00Z"), ZoneOffset.UTC);
        UUID ana = UUID.randomUUID();
        RecorrenciasDoUsuario recorrencias =
                new RecorrenciasDoUsuario(new RecorrenciaRepositoryEmMemoria(), () -> ana, new Calendario(clock));

        assertThat(recorrencias.mesAtual()).isEqualTo(YearMonth.of(2026, 12));
    }
}
