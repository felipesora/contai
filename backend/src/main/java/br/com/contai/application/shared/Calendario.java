package br.com.contai.application.shared;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

/**
 * O dia de hoje para o usuário. O Clock da aplicação é UTC, e às 22h em São Paulo já é o dia seguinte em UTC:
 * data de referência e data de lançamento usam sempre este fuso.
 */
@Component
public class Calendario {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final Clock clock;

    public Calendario(Clock clock) {
        this.clock = clock;
    }

    public LocalDate hoje() {
        return LocalDate.now(clock.withZone(FUSO));
    }
}
